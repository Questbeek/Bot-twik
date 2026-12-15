package dev.botdeck;

import de.maxhenkel.voicechat.Voicechat;
import de.maxhenkel.voicechat.natives.OpusManager;
import de.maxhenkel.voicechat.net.RequestSecretPacket;
import de.maxhenkel.voicechat.net.SecretPacket;
import de.maxhenkel.voicechat.voice.client.InitializationData;
import de.maxhenkel.voicechat.voice.common.*;
import io.netty.buffer.Unpooled;
import java.net.*;
import java.nio.*;
import java.util.*;
import javax.sound.sampled.AudioSystem;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;

// Optional implementation for 2.6.27. No ClientManager, microphone, or global voice events.
final class Svc implements Voice.Link {
  static void request(Connection c) {
    c.send(
        new ServerboundCustomPayloadPacket(
            new RequestSecretPacket(Voicechat.COMPATIBILITY_VERSION)));
  }

  static Svc open(Connection c, Object payload, UUID player) {
    if (!(payload instanceof SecretPacket p) || !player.equals(p.getPlayerUUID()))
      throw new IllegalArgumentException();
    String host =
        c.getRemoteAddress() instanceof InetSocketAddress a
            ? a.getAddress().getHostAddress()
            : "127.0.0.1";
    return new Svc(new InitializationData(host, p));
  }

  final InitializationData data;
  private final Voice.Gate gate = new Voice.Gate();
  private volatile DatagramSocket socket;
  private volatile boolean ready, closed;
  private long sequence;

  private Svc(InitializationData d) {
    data = d;
    Thread.ofPlatform().daemon().name("BotDeck audio").start(this::run);
  }

  public Voice.Gate gate() {
    return gate;
  }

  public boolean ready() {
    return ready && !closed;
  }

  public boolean failed() {
    return closed;
  }

  public void close() {
    closed = true;
    ready = false;
    gate.finish();
    var sock = socket;
    if (sock != null) sock.close();
  }

  private void send(Packet<?> p) throws Exception {
    byte[] bytes = new NetworkMessage(p).write(data.getSecret());
    var b = new FriendlyByteBuf(Unpooled.buffer(bytes.length + 24));
    try {
      b.writeByte(NetworkMessage.MAGIC_BYTE);
      b.writeUUID(data.getPlayerUUID());
      b.writeByteArray(bytes);
      socket.send(new DatagramPacket(b.array(), b.readableBytes()));
    } finally {
      b.release();
    }
  }

  private Object read(DatagramPacket dp) throws Exception {
    dp.setLength(dp.getData().length);
    try {
      socket.receive(dp);
    } catch (SocketTimeoutException timeout) {
      return null;
    }
    var b = new FriendlyByteBuf(Unpooled.wrappedBuffer(dp.getData(), 0, dp.getLength()));
    try {
      if (b.readByte() != NetworkMessage.MAGIC_BYTE) return null;
      var m =
          NetworkMessage.readFromBytes(
              dp.getSocketAddress(),
              data.getSecret(),
              b.readByteArray(Utils.MAX_VOICE_CHAT_PACKET_SIZE),
              System.currentTimeMillis());
      return m == null ? null : m.getPacket();
    } catch (Exception ignored) {
      return null;
    } finally {
      b.release();
    }
  }

  private void run() {
    try (var udp = new DatagramSocket()) {
      socket = udp;
      if (closed) return;
      udp.connect(InetAddress.getByName(data.getServerIP()), data.getServerPort());
      udp.setSoTimeout(10);
      var encoder = OpusManager.createEncoder(data.getCodec().getMode());
      try {
        var clips = new HashMap<String, short[]>();
        for (String name : Voice.sounds) {
          try (var in =
              AudioSystem.getAudioInputStream(
                  Svc.class.getResource("/assets/botdeck/audio/" + name + ".wav"))) {
            var raw =
                ByteBuffer.wrap(in.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
            var samples = new short[raw.remaining()];
            raw.get(samples);
            clips.put(name, samples);
          }
        }
        var dp = new DatagramPacket(new byte[65507], 65507);
        boolean auth = false;
        long last = System.nanoTime(), next = 0, due = 0;
        int index = 0;
        short[] frame = new short[960];
        while (!closed) {
          long now = System.nanoTime();
          if (now - last
              > (ready ? Math.max(10000L, data.getKeepAlive() * 10L) : 15000L) * 1000000L) return;
          if (!ready && now >= next) {
            if (auth) send(new ConnectionCheckPacket());
            else send(new AuthenticatePacket(data.getPlayerUUID(), data.getSecret()));
            next = now + 1000000000L;
          }
          String name = gate.sound.get();
          if (ready && name != null && now >= due) {
            var pcm = clips.get(name);
            if (index >= pcm.length) {
              send(new MicPacket(new byte[0], false, sequence++));
              encoder.resetState();
              index = 0;
              due = 0;
              gate.finish();
            } else {
              int volume = BotDeck.settings.volume;
              for (int i = 0; i < 960; i++)
                frame[i] = index < pcm.length ? (short) (pcm[index++] * volume / 100) : 0;
              send(new MicPacket(encoder.encode(frame), false, sequence++));
              due = Math.max(due + 20000000L, now + 10000000L);
              if (index == 960) due = now + 20000000L;
            }
          }
          Object packet = read(dp);
          if (packet instanceof AuthenticateAckPacket && !auth) {
            auth = true;
            next = 0;
          } else if (packet instanceof ConnectionCheckAckPacket && auth) {
            ready = true;
            last = System.nanoTime();
          } else if (packet instanceof KeepAlivePacket) {
            last = System.nanoTime();
            send(new KeepAlivePacket());
          } else if (packet instanceof PingPacket ping) send(ping);
        }
      } finally {
        encoder.close();
      }
    } catch (Exception | LinkageError e) {
      if (!closed)
        dev.exocutor.tandem.Tandem.LOG.warn(
            "BotDeck voice stopped ({})", e.getClass().getSimpleName());
    } finally {
      close();
    }
  }
}
