package dev.botdeck;

import java.util.HashMap;

final class AnimationManager {
  final HashMap<String, Double> values = new HashMap<>();
  long last = System.nanoTime();
  boolean active, instant;
  double dt;

  void begin(long now, boolean reduced) {
    instant = reduced || !ThemeManager.animate;
    dt = Math.min(.12, (now - last) / 1e9) * ThemeManager.speed / 100;
    last = now;
    active = false;
  }

  double to(String id, double target) {
    return to(id, target, target);
  }

  double to(String id, double target, double initial) {
    double v = values.getOrDefault(id, initial);
    v = instant ? target : target + (v - target) * Math.exp(-dt * 18);
    if (Math.abs(v - target) < .008) v = target;
    else active = true;
    values.put(id, v);
    return v;
  }

  int color(int rgb) {
    return (int) to("r", rgb >> 16) << 16
        | (int) to("g", rgb >> 8 & 255) << 8
        | (int) to("b", rgb & 255);
  }
}
