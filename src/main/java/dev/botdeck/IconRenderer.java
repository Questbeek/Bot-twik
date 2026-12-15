package dev.botdeck;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;
import javax.imageio.ImageIO;

final class IconRenderer {
  static final Map<String, BufferedImage> originals = new HashMap<>();
  static final LinkedHashMap<Long, BufferedImage> tinted = new LinkedHashMap<>(128, .75f, true);

  static void draw(Graphics2D g, String name, int x, int y, int n, int color) {
    var src =
        originals.computeIfAbsent(
            name,
            k -> {
              try (var in =
                  IconRenderer.class.getResourceAsStream("/assets/botdeck/icons/" + k + ".png")) {
                return ImageIO.read(in);
              } catch (Exception e) {
                throw new IllegalStateException(k, e);
              }
            });
    long key = ((long) name.hashCode() << 32) | (color & 0xffffffL);
    var img = tinted.get(key);
    if (img == null) {
      if (tinted.size() >= 120) tinted.remove(tinted.keySet().iterator().next());
      img = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
      Graphics2D b = img.createGraphics();
      b.drawImage(src, 0, 0, null);
      b.setComposite(AlphaComposite.SrcIn);
      b.setColor(new Color(color));
      b.fillRect(0, 0, 128, 128);
      b.dispose();
      tinted.put(key, img);
    }
    g.drawImage(img, x, y, n, n, null);
  }
}
