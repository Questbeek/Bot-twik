package dev.botdeck;

import static dev.botdeck.ThemeManager.*;

import java.awt.*;
import java.awt.geom.*;

final class RoundedRenderer {
  Graphics2D g;
  int accent, light, base, edge, tile;
  static final int WHITE = 0xf9f8fc, MUTED = 0xbcb9c4, GREEN = 0x67ed97, RED = 0xff7483;

  static int mix(int a, int b, double t) {
    t = Math.max(0, Math.min(1, t));
    int v = 0;
    for (int s = 0; s < 24; s += 8)
      v |= (int) (((a >> s) & 255) * (1 - t) + ((b >> s) & 255) * t) << s;
    return v;
  }

  static Color rgba(int rgb, int alpha) {
    return new Color(rgb & 0xffffff | Math.clamp(alpha, 0, 255) << 24, true);
  }

  void start(Graphics2D g, int accent) {
    this.g = g;
    this.accent = accent;
    light = mix(accent, ThemeManager.light(), .95);
    base = bases[theme];
    edge = mix(base, accent, theme == 0 ? .42 : .3);
    tile = mix(base, 0xffffff, .035);
  }

  void text(String value, int x, int y, int w, int f, int size, int c) {
    FontRenderer.text(g, value, x, y, w, f, size, c, false);
  }

  void center(String value, int x, int y, int w, int f, int size, int c) {
    FontRenderer.text(g, value, x, y, w, f, size, c, true);
  }

  void icon(String name, int x, int y, int n, int c) {
    IconRenderer.draw(g, name, x, y, n, c);
  }

  void line(int x, int y, int a, int b, int color, float stroke) {
    g.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.setColor(new Color(color));
    g.drawLine(x, y, a, b);
  }

  Shape shape(int x, int y, int w, int h, int r) {
    float arc = Math.min(h, r * round / 9f);
    return new RoundRectangle2D.Float(x, y, w, h, arc, arc);
  }

  void stroke(Shape s, int c, float thick, int strength) {
    if (strength > 0 && glow > 0)
      for (int k : new int[] {16, 10, 6, 3}) {
        g.setStroke(new BasicStroke(thick + k));
        g.setColor(
            rgba(c, (int) (strength * glow * .0001 * (k > 10 ? 9 : k > 6 ? 15 : k > 3 ? 26 : 49))));
        g.draw(s);
      }
    g.setStroke(new BasicStroke(thick));
    g.setColor(new Color(c));
    g.draw(s);
  }

  void panel(int x, int y, int w, int h, int r, int top, int bottom, int border, int neon) {
    Shape a = shape(x, y, w, h, r);
    g.setPaint(
        new GradientPaint(
            x, y, rgba(top, opacity * 255 / 100), x, y + h, rgba(bottom, opacity * 255 / 100)));
    g.fill(a);
    if (border >= 0) stroke(a, border, line / 10f * (neon > 0 ? 1 : .72f), neon);
  }

  void card(int x, int y, int w, int h) {
    panel(x, y, w, h, 14, tile, base, edge, 0);
  }

  void lightBox(int x, int y, int w, int h, int r, int power) {
    panel(x, y, w, h, r, mix(accent, 0x19081a, .24), mix(base, accent, .26), light, power);
    var clip = g.getClip();
    g.clip(shape(x, y, w, h, r));
    g.setPaint(new GradientPaint(x, y + h, rgba(accent, 190), x, y + h - 14, rgba(accent, 0)));
    g.fillRect(x, y, w, h);
    g.setClip(clip);
  }

  void dot(int x, int y, int radius, int color) {
    g.setColor(rgba(color, 38));
    g.fillOval(x - radius - 4, y - radius - 4, radius * 2 + 8, radius * 2 + 8);
    g.setColor(new Color(color));
    g.fillOval(x - radius, y - radius, radius * 2, radius * 2);
  }
}
