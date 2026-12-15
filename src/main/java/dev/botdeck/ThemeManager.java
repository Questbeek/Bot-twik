package dev.botdeck;

import java.util.*;

final class ThemeManager {
  static String[] names = {"Amber", "Amethyst", "Glacier", "Emerald", "Monochrome"};
  static int[] accents = {0xff841c, 0xd32ce6, 0x46caff, 0x38d993, 0xd0d0d0},
      lights = {0xffbc55, 0xf29aff, 0xb8f6ff, 0x91ffd4, 0xffffff},
      bases = {0x101012, 0x110c18, 0x09131e, 0x081513, 0x101012};
  static int theme,
      custom = -1,
      glow = 80,
      opacity = 96,
      round = 18,
      line = 16,
      scale = 100,
      speed = 100;
  static boolean blur = true, animate = true;
  static final Map<String, String> presets = new LinkedHashMap<>();

  static int accent() {
    return custom < 0 ? accents[theme] : custom;
  }

  static int light() {
    return custom < 0 ? lights[theme] : RoundedRenderer.mix(custom, 0xffffff, .45);
  }

  static void select(int t) {
    theme = t;
    custom = -1;
  }

  static void reset() {
    select(0);
    glow = 80;
    opacity = 96;
    round = 18;
    line = 16;
    scale = speed = 100;
    blur = animate = true;
  }

  static String pack() {
    return String.join(
        ",",
        "" + theme,
        "" + custom,
        "" + glow,
        "" + opacity,
        "" + round,
        "" + line,
        "" + scale,
        "" + speed,
        "" + blur,
        "" + animate);
  }

  static void restore(String data) {
    try {
      String[] a = data.split(",");
      if (a.length != 10) return;
      int[] z = Arrays.stream(a, 0, 8).mapToInt(Integer::parseInt).toArray();
      theme = Math.clamp(z[0], 0, 4);
      custom = Math.clamp(z[1], -1, 0xffffff);
      glow = Math.clamp(z[2], 0, 100);
      opacity = Math.clamp(z[3], 45, 100);
      round = Math.clamp(z[4], 0, 32);
      line = Math.clamp(z[5], 5, 35);
      scale = Math.clamp(z[6], 65, 135);
      speed = Math.clamp(z[7], 30, 220);
      blur = Boolean.parseBoolean(a[8]);
      animate = Boolean.parseBoolean(a[9]);
    } catch (NumberFormatException ignored) {
    }
  }

  static void load(Properties p) {
    restore(p.getProperty("ui.style", ""));
    presets.clear();
    p.stringPropertyNames().stream()
        .filter(k -> k.startsWith("ui.saved."))
        .sorted()
        .forEach(k -> presets.put(k.substring(9), p.getProperty(k)));
  }

  static void write(Properties p) {
    p.setProperty("ui.style", pack());
    presets.forEach((n, v) -> p.setProperty("ui.saved." + n, v));
  }
}
