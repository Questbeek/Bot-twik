package dev.botdeck;

import dev.exocutor.tandem.Session;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class Voice {
  interface Link {
    boolean ready();

    boolean failed();

    void close();

    Gate gate();
  }

  static final class Gate {
    final AtomicReference<String> sound = new AtomicReference<>();

    boolean start(String name) {
      return sound.compareAndSet(null, name);
    }

    void finish() {
      sound.set(null);
    }
  }

  static final String[] sounds = {"happy", "angry", "sad", "surprised", "meow", "myr"};
  private static Link link;
  private static Connection requested;
  private static long retry;
  static String state = "offline";

  static String playing() {
    return link == null ? null : link.gate().sound.get();
  }

  static boolean available() {
    return BotDeck.settings.voice && link != null && link.ready();
  }

  static boolean play(String name) {
    return available() && link.gate().start(name);
  }

  static void close() {
    if (link != null) link.close();
    link = null;
    requested = null;
    retry = 0;
    state = "offline";
  }

  static void tick(Session s) {
    if (!BotDeck.settings.voice) {
      close();
      state = "off";
      return;
    }
    if (link != null) {
      if (!link.failed()) {
        state = link.ready() ? "online" : "connecting";
        return;
      }
      close();
      state = "voiceError";
      retry = System.nanoTime() + 30_000_000_000L;
    }
    long now = System.nanoTime();
    if (now < retry) {
      if (requested != null && retry - now < 20_000_000_000L) state = "voiceError";
      return;
    }
    retry = now + 30_000_000_000L;
    var mod = FabricLoader.getInstance().getModContainer("voicechat");
    if (mod.isEmpty()
        || !mod.get().getMetadata().getVersion().getFriendlyString().startsWith("2.6.27+26.3")) {
      state = "needSvc";
      return;
    }
    requested = s.connection;
    try {
      state = "connecting";
      Svc.request(requested);
    } catch (Exception | LinkageError e) {
      state = "voiceError";
      requested = null;
    }
  }

  public static boolean allowed(CustomPacketPayload p) {
    return p.type().id().toString().equals("voicechat:request_secret");
  }

  public static void receive(Connection c, CustomPacketPayload p) {
    if (!p.type().id().toString().equals("voicechat:secret")) return;
    net.minecraft.client.Minecraft.getInstance()
        .execute(
            () -> {
              Session s = BotDeck.bot;
              if (s == null
                  || s.closed
                  || s.connection != c
                  || c != requested
                  || !BotDeck.settings.voice
                  || link != null) return;
              try {
                link = Svc.open(c, p, s.player.getUUID());
                requested = null;
              } catch (Exception | LinkageError e) {
                state = "voiceError";
                requested = null;
              }
            });
  }
}
