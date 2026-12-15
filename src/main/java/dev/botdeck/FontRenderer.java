package dev.botdeck;

import java.awt.*;
import java.util.HashMap;

final class FontRenderer {
  static final Font[] fonts = new Font[7];
  static final HashMap<Integer, Font> sizes = new HashMap<>();

  static {
    int i = 0;
    for (String name :
        new String[] {
          "Inter-Regular",
          "Inter-Medium",
          "Inter-SemiBold",
          "Montserrat-Bold",
          "Montserrat-ExtraBold",
          "JetBrainsMono-Medium",
          "JetBrainsMono-Bold"
        }) {
      try (var stream =
          FontRenderer.class.getResourceAsStream("/assets/botdeck/fonts/" + name + ".ttf")) {
        fonts[i++] = Font.createFont(Font.TRUETYPE_FONT, stream);
      } catch (Exception e) {
        throw new IllegalStateException(name, e);
      }
    }
  }

  static Font get(int face, int size) {
    return sizes.computeIfAbsent(face * 100 + size, k -> fonts[face].deriveFont((float) size));
  }

  static int width(Graphics2D g, String v, int f, int size) {
    return g.getFontMetrics(get(f, size)).stringWidth(v);
  }

  static void text(
      Graphics2D g, String v, int x, int cy, int max, int f, int size, int color, boolean center) {
    if (v == null || v.isEmpty() || max <= 0) return;
    g.setFont(get(f, size));
    var m = g.getFontMetrics();
    if (m.stringWidth(v) > max) {
      int n = v.length();
      while (n > 0 && m.stringWidth(v.substring(0, n) + "…") > max) n--;
      v = v.substring(0, n) + "…";
    }
    g.setColor(new Color(color));
    g.drawString(
        v,
        x + (center ? (max - m.stringWidth(v)) / 2 : 0),
        cy + (m.getAscent() - m.getDescent()) / 2);
  }
}
