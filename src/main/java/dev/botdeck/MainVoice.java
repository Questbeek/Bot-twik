package dev.botdeck;

import dev.exocutor.tandem.Session;
import net.fabricmc.loader.api.FabricLoader;

// Only loaded when the user opts into primary-account sound effects.
final class MainVoice {
  static class Supported {
    static final boolean PRESENT =
        FabricLoader.getInstance()
            .getModContainer("voicechat")
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString().equals("2.6.27+26.3"))
            .orElse(false);
  }

  private static final Voice.Gate gate = new Voice.Gate();
  static String state = "off";
  static volatile long generation;

  static String playing() {
    return gate.sound.get();
  }

  static boolean available() {
    return BotDeck.mainSettings.voice && state.equals("online");
  }

  static synchronized void close() {
    generation++;
    state = "off";
    gate.finish();
  }

  static void tick(Session s) {
    if (!BotDeck.mainSettings.voice) {
      if (!state.equals("off")) close();
      return;
    }
    if (!Supported.PRESENT) {
      state = "needSvc";
      return;
    }
    try {
      state = PrimarySender.connected(s) ? "online" : "voiceError";
    } catch (LinkageError | RuntimeException failure) {
      state = "voiceError";
    }
  }

  static boolean play(String name) {
    if (!available() || !gate.start(name)) return false;
    try {
      var s = BotDeck.primary;
      if (s != null && s.ready() && PrimarySender.start(s, name, generation)) return true;
    } catch (Exception | LinkageError e) {
      state = "voiceError";
    }
    gate.finish();
    return false;
  }

  static synchronized void done(long token) {
    if (token == generation) gate.finish();
  }
}
