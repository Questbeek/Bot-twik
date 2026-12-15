package dev.botdeck;

import java.nio.file.Files;
import java.util.Properties;

public final class PolicyTest {
  static int checks;

  static void check(boolean value) {
    checks++;
    if (!value) throw new AssertionError("Case " + checks);
  }

  public static void main(String[] args) throws Exception {
    var cfg = new Settings();
    var owner = java.util.UUID.randomUUID();
    var self = java.util.UUID.randomUUID();
    var guest = java.util.UUID.randomUUID();
    check(!Commands.permitted(cfg, owner, self, owner));
    cfg.remote = true;
    check(Commands.permitted(cfg, owner, self, owner));
    check(!Commands.permitted(cfg, owner, self, guest));
    check(!Commands.permitted(cfg, owner, self, null));
    cfg.trusted.put(guest, "Guest");
    check(Commands.permitted(cfg, owner, self, guest));
    check(!Commands.permitted(cfg, owner, self, self));
    check(cfg.reactions.equals(java.util.Set.of("direct")));
    cfg.page = 5;
    cfg.scroll[5] = 12;
    cfg.reactions.add("lava");
    cfg.volume = 45;
    var copy = Settings.from(cfg.properties());
    check(copy.trusted.equals(cfg.trusted) && copy.reactions.equals(cfg.reactions));
    check(copy.page == 5 && copy.volume == 45 && copy.scroll[5] == 12);
    for (String side : java.util.List.of("l", "r")) {
      for (int i = 1; i <= 500; i++) {
        check(
            Commands.click(cfg, "clicker-" + side + "-" + i + "-click")
                .equals("Автокликер включен"));
        check((side.equals("l") ? cfg.left : cfg.right).rate == i);
      }
      for (String bad : java.util.List.of("-1", "0", "501", "1000", "2.2", "NaN", ""))
        check(
            Commands.click(cfg, "clicker-" + side + "-" + bad + "-click").equals(Commands.invalid));
      check(Commands.click(cfg, "clicker-" + side + "-hold").equals("Автокликер включен"));
      check(Commands.click(cfg, "clicker-" + side + "-5-hold").equals("Автокликер включен"));
    }
    check(cfg.left.hold && cfg.right.hold && cfg.clicking);
    check(Commands.click(cfg, "clicker-off").equals("Автокликер выключен"));
    check(!cfg.left.enabled && !cfg.right.enabled && !cfg.clicking);
    var gate = new Voice.Gate();
    for (int round = 0; round < 50; round++) {
      check(
          java.util.stream.IntStream.range(0, 32).parallel().filter(v -> gate.start("" + v)).count()
              == 1);
      check(!gate.start("sad"));
      gate.finish();
      check(gate.sound.get() == null);
    }
    check(Damage.group("minecraft:lava").equals("lava"));
    check(Damage.group("minecraft:on_fire").equals("flame"));
    check(!Damage.group("minecraft:generic").equals("other"));
    Properties p = new Properties();
    p.setProperty("enabled", "true");
    p.setProperty("interval", "bad");
    p.setProperty("jump", "true");
    p.setProperty("name", "bad name");
    p.setProperty("right.unit", "1");
    p.setProperty("right.rate", "0");
    Settings s = Settings.from(p);
    check(
        !s.clicking && s.refill && !s.properties().containsKey("jump") && s.name.equals("AFK_Bot"));
    check(s.right.nanos() == 2_000_000L);
    s.left.enabled = s.right.hold = s.clicking = s.hud = true;
    s.threshold = 8;
    var file = Files.createTempFile("botdeck", ".properties");
    try {
      Settings.write(file, s.properties());
      var t = Settings.from(Settings.read(file));
      check(t.left.enabled && t.right.hold && t.threshold == 8 && t.hud && !t.clicking);
    } finally {
      Files.deleteIfExists(file);
    }
    for (int rate = 1; rate <= 500; rate++) {
      Pulse pulse = new Pulse();
      int count = 0;
      for (long i = 0; i < 200; i++) {
        int n = pulse.count(i * 50_000_000L, 1_000_000_000L / rate);
        check(n >= 0 && n <= 25);
        count += n;
      }
      check(count == rate * 10);
    }
    Pulse pulse = new Pulse();
    check(pulse.count(0, 2000000L) == 25);
    check(pulse.count(5000000000L, 2000000L) == 25);
    for (int i = 1; i <= 100; i++)
      check(pulse.count(5000000000L + i * 50000000L + (i % 2) * 16000000L, 2000000L) == 25);
    s.refill = false;
    s.right.rate = 500;
    s.right.unit = 0;
    var migrated = Settings.from(s.properties());
    check(!migrated.refill && migrated.right.rate == 500);
    System.out.println("BotDeck: " + checks + " checks passed");
  }
}
