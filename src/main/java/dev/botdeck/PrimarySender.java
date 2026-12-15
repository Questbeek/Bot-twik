package dev.botdeck;

import de.maxhenkel.voicechat.natives.OpusManager;
import de.maxhenkel.voicechat.voice.client.*;
import de.maxhenkel.voicechat.voice.common.*;
import dev.exocutor.tandem.Session;
import java.nio.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;
import javax.sound.sampled.AudioSystem;

// Primary SVC already owns its socket. Never open another microphone or take over its lifecycle.
final class PrimarySender {
  static final Map<String, short[]> clips = new java.util.concurrent.ConcurrentHashMap<>();

  static boolean connected(Session s) {
    var client = ClientManager.getClient();
    var c = client == null ? null : client.getConnection();
    return c != null
        && c.isConnected()
        && c.isInitialized()
        && s.player.getUUID().equals(c.getData().getPlayerUUID());
  }

  static boolean start(Session s, String name, long token) throws Exception {
    if (!connected(s)) return false;
    var client = ClientManager.getClient();
    var c = client.getConnection();
    var mic = client.getMicThread();
    if (mic == null || mic.isTalking()) return false;
    var field = MicThread.class.getDeclaredField("sequenceNumber");
    if (!field.trySetAccessible()) return false;
    AtomicLong sequence = (AtomicLong) field.get(mic);
    Thread.ofPlatform()
        .daemon()
        .name("BotDeck primary clip")
        .start(
            () -> {
              try {
                var pcm = clips.get(name);
                if (pcm == null) {
                  try (var in =
                      AudioSystem.getAudioInputStream(
                          PrimarySender.class.getResource(
                              "/assets/botdeck/audio/" + name + ".wav"))) {
                    var data =
                        ByteBuffer.wrap(in.readAllBytes())
                            .order(ByteOrder.LITTLE_ENDIAN)
                            .asShortBuffer();
                    pcm = new short[data.remaining()];
                    data.get(pcm);
                    clips.put(name, pcm);
                  }
                }
                var encoder = OpusManager.createEncoder(c.getData().getCodec().getMode());
                try {
                  var frame = new short[960];
                  long due = System.nanoTime();
                  for (int index = 0; ; ) {
                    while (System.nanoTime() < due) LockSupport.parkNanos(due - System.nanoTime());
                    if (token != MainVoice.generation
                        || client.getConnection() != c
                        || !c.isConnected()
                        || mic != client.getMicThread()
                        || mic.isTalking()) return;
                    boolean stop = index >= pcm.length;
                    int volume = BotDeck.mainSettings.volume;
                    if (!stop)
                      for (int i = 0; i < 960; i++)
                        frame[i] = index < pcm.length ? (short) (pcm[index++] * volume / 100) : 0;
                    if (!c.sendToServer(
                            new NetworkMessage(
                                new MicPacket(
                                    stop ? new byte[0] : encoder.encode(frame),
                                    false,
                                    sequence.getAndIncrement())))
                        || stop) return;
                    due = Math.max(due + 20000000L, System.nanoTime() + 10000000L);
                  }
                } finally {
                  encoder.close();
                }
              } catch (Exception | LinkageError e) {
                dev.exocutor.tandem.Tandem.LOG.warn("BotDeck primary audio failed", e);
              } finally {
                MainVoice.done(token);
              }
            });
    return true;
  }
}
