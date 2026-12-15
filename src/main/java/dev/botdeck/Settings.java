package dev.botdeck;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

public final class Settings {
  public boolean remote, voice = true, emotions = true, happy = true, sad = true, damage = true;
  public int page;
  public volatile int volume = 85;
  public final int[] scroll = new int[8];
  public final java.util.Map<java.util.UUID, String> trusted = new java.util.LinkedHashMap<>();
  public final java.util.Set<String> reactions =
      new java.util.HashSet<>(java.util.Set.of("direct"));
  public String name = "AFK_Bot";
  public boolean refill = true;
  public boolean respawn;
  public boolean reconnect;
  public boolean lowHealth;
  public boolean clicking, hud, reducedMotion;
  public final Channel left = new Channel(), right = new Channel();
  public int threshold = 6;

  public static final class Channel {
    public boolean enabled, hold;
    public int rate = 4, unit;

    public int max() {
      return switch (unit) {
        case 1 -> 60000;
        case 2 -> 600;
        default -> 500;
      };
    }

    public int min() {
      return unit == 1 ? 2 : 1;
    }

    public long nanos() {
      return switch (unit) {
        case 1 -> rate * 1000000L;
        case 2 -> rate * 1000000000L;
        default -> 1000000000L / rate;
      };
    }

    public void setUnit(int value) {
      long duration = nanos();
      unit = value;
      rate =
          Math.clamp(
              Math.round(
                  switch (unit) {
                    case 1 -> duration / 1e6;
                    case 2 -> duration / 1e9;
                    default -> 1e9 / duration;
                  }),
              min(),
              max());
    }

    void load(Properties p, String k) {
      enabled = flag(p, k + ".enabled");
      hold = flag(p, k + ".hold");
      unit = number(p, k + ".unit", 0, 0, 2);
      rate = number(p, k + ".rate", unit == 1 ? 250 : 4, min(), max());
    }

    void save(Properties p, String k) {
      p.setProperty(k + ".enabled", "" + enabled);
      p.setProperty(k + ".hold", "" + hold);
      p.setProperty(k + ".rate", "" + rate);
      p.setProperty(k + ".unit", "" + unit);
    }
  }

  private static int number(Properties p, String k, int fallback, int min, int max) {
    try {
      return Math.clamp(Long.parseLong(p.getProperty(k)), min, max);
    } catch (NumberFormatException e) {
      return fallback;
    }
  }

  public Properties properties() {
    Properties var1 = new Properties();
    var1.setProperty("name", this.name);
    var1.setProperty("refill", "" + refill);
    left.save(var1, "left");
    right.save(var1, "right");
    var1.setProperty("threshold", "" + threshold);
    var1.setProperty("hud", "" + hud);
    var1.setProperty("reducedMotion", "" + reducedMotion);
    var1.setProperty("respawn", this.respawn + "");
    var1.setProperty("reconnect", this.reconnect + "");
    var1.setProperty("lowHealth", this.lowHealth + "");
    var1.setProperty("remote", "" + remote);
    var1.setProperty("voice", "" + voice);
    var1.setProperty("emotions", "" + emotions);
    var1.setProperty("happy", "" + happy);
    var1.setProperty("sad", "" + sad);
    var1.setProperty("damage", "" + damage);
    var1.setProperty("page", "" + page);
    var1.setProperty("volume", "" + volume);
    trusted.forEach((id, n) -> var1.setProperty("trust." + id, n));
    var1.setProperty("reactions", String.join(",", reactions));
    for (int i = 0; i < 8; i++) var1.setProperty("scroll." + i, "" + scroll[i]);
    return var1;
  }

  public static Settings from(Properties var0) {
    Settings var1 = new Settings();
    for (String k : var0.stringPropertyNames())
      if (k.startsWith("trust.") && var0.getProperty(k).matches("[a-zA-Z0-9_]{3,16}"))
        try {
          var1.trusted.put(java.util.UUID.fromString(k.substring(6)), var0.getProperty(k));
        } catch (IllegalArgumentException ignored) {
        }
    for (int i = 0; i < 8; i++) var1.scroll[i] = number(var0, "scroll." + i, 0, 0, 10000);
    var1.reactions.clear();
    for (String k : var0.getProperty("reactions", "direct").split(","))
      if (!k.isBlank()) var1.reactions.add(k);
    var1.page = number(var0, "page", 2, 0, 999);
    if (var1.page == 1 || var1.page >= 8) var1.page = 0;
    var1.volume = number(var0, "volume", 85, 0, 100);
    var1.remote = Boolean.parseBoolean(var0.getProperty("remote", "" + var1.remote));
    var1.voice = Boolean.parseBoolean(var0.getProperty("voice", "" + var1.voice));
    var1.emotions = Boolean.parseBoolean(var0.getProperty("emotions", "" + var1.emotions));
    var1.happy = Boolean.parseBoolean(var0.getProperty("happy", "" + var1.happy));
    var1.sad = Boolean.parseBoolean(var0.getProperty("sad", "" + var1.sad));
    var1.damage = Boolean.parseBoolean(var0.getProperty("damage", "" + var1.damage));
    var1.name = var0.getProperty("name", var1.name);

    var1.refill = Boolean.parseBoolean(var0.getProperty("refill", "true"));
    if (!var1.name.matches("[A-Za-z0-9_]{3,16}")) var1.name = "AFK_Bot";
    var1.left.load(var0, "left");
    var1.right.load(var0, "right");
    var1.threshold = number(var0, "threshold", 6, 1, 40);
    var1.hud = flag(var0, "hud");
    var1.reducedMotion = flag(var0, "reducedMotion");
    var1.respawn = flag(var0, "respawn");
    var1.reconnect = flag(var0, "reconnect");
    var1.lowHealth = flag(var0, "lowHealth");
    return var1;
  }

  private static boolean flag(Properties var0, String var1) {
    return Boolean.parseBoolean(var0.getProperty(var1, "false"));
  }

  public static Properties read(Path var0) throws IOException {
    Properties var1 = new Properties();
    if (Files.exists(var0)) {
      try (InputStream var2 = Files.newInputStream(var0)) {
        var1.load(var2);
      }
    }

    return var1;
  }

  public static void write(Path var0, Properties var1) throws IOException {
    Files.createDirectories(var0.getParent());
    Path var2 = Files.createTempFile(var0.getParent(), "write-", ".tmp");

    try {
      try (OutputStream var3 = Files.newOutputStream(var2)) {
        var1.store(var3, "BotDeck");
      }

      try {
        Files.move(var2, var0, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
      } catch (AtomicMoveNotSupportedException var12) {
        Files.move(var2, var0, StandardCopyOption.REPLACE_EXISTING);
      }
    } finally {
      Files.deleteIfExists(var2);
    }
  }
}
