package dev.botdeck;

import java.awt.*;
import java.awt.image.*;
import java.nio.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

final class UiSurface {
  final Identifier id;
  DynamicTexture texture;
  BufferedImage image;
  int[] pixels;

  UiSurface(String name) {
    id = Identifier.fromNamespaceAndPath("botdeck", "runtime/" + name);
  }

  Graphics2D begin(int w, int h, double scale) {
    int pw = (int) Math.round(w * scale), ph = (int) Math.round(h * scale);
    if (image == null || image.getWidth() != pw || image.getHeight() != ph) {
      close();
      image = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
      pixels = new int[pw * ph];
      texture = new DynamicTexture("BotDeck " + id, pw, ph, false);
      Minecraft.getInstance().getTextureManager().register(id, texture);
    }
    Graphics2D g = image.createGraphics();
    g.setComposite(AlphaComposite.Clear);
    g.fillRect(0, 0, pw, ph);
    g.setComposite(AlphaComposite.SrcOver);
    g.scale((double) pw / w, (double) ph / h);
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(
        RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setRenderingHint(
        RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    g.setRenderingHint(
        RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    return g;
  }

  void upload(Graphics2D g) {
    g.dispose();
    int[] a = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
    for (int i = 0; i < a.length; i++) {
      int v = a[i];
      pixels[i] = (v & 0xff00ff00) | ((v & 255) << 16) | ((v >> 16) & 255);
    }
    texture.getPixels().getPixelBytes().order(ByteOrder.nativeOrder()).asIntBuffer().put(pixels);
    texture.upload();
  }

  void show(GuiGraphicsExtractor g, float x, float y, float scale, int w, int h) {
    var m = g.pose();
    m.pushMatrix();
    m.translate(x, y);
    m.scale(scale, scale);
    g.blit(id, 0, 0, w, h, 0, 1, 0, 1);
    m.popMatrix();
  }

  void close() {
    if (texture != null) Minecraft.getInstance().getTextureManager().release(id);
    texture = null;
    image = null;
    pixels = null;
  }
}
