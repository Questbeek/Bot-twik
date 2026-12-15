package dev.exocutor.tandem;

import dev.exocutor.tandem.mixin.GameRenderStateAccess;
import dev.exocutor.tandem.mixin.MinecraftAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;

public final class RenderContext {
  public final LevelRenderer renderer;
  public final LevelExtractor extractor;
  public final LevelRenderState state;
  private final boolean owned;
  private boolean closed;
  private int width;
  private int height;

  private RenderContext(
      LevelRenderer var1, LevelExtractor var2, LevelRenderState var3, boolean var4) {
    this.renderer = var1;
    this.extractor = var2;
    this.state = var3;
    this.owned = var4;
    this.width = Tandem.client().getWindow().getWidth();
    this.height = Tandem.client().getWindow().getHeight();
  }

  public static RenderContext current(Minecraft var0) {
    return new RenderContext(
        var0.levelRenderer,
        var0.levelExtractor,
        var0.gameRenderer.gameRenderState().levelRenderState,
        false);
  }

  public static RenderContext create(Minecraft var0) {
    GameRenderState var1 = var0.gameRenderer.gameRenderState();
    LevelRenderState var2 = var1.levelRenderState;
    LevelRenderState var3 = new LevelRenderState();
    ((GameRenderStateAccess) var1).tandem$level(var3);

    RenderContext var5;
    try {
      LevelRenderer var4 =
          new LevelRenderer(
              var0.getEntityRenderDispatcher(),
              var0.getBlockEntityRenderDispatcher(),
              var0.getModelManager(),
              var0.getTextureManager(),
              var0.getAtlasManager(),
              var0.getShaderManager(),
              var0.gameRenderer,
              var0.getWindow().getWidth(),
              var0.getWindow().getHeight());
      var5 = new RenderContext(var4, new LevelExtractor(var0, var3, var4), var3, true);
    } finally {
      ((GameRenderStateAccess) var1).tandem$level(var2);
    }

    return var5;
  }

  public void bind(Minecraft var1) {
    MinecraftAccess var2 = (MinecraftAccess) var1;
    var2.tandem$renderer(this.renderer);
    var2.tandem$extractor(this.extractor);
    ((GameRenderStateAccess) var1.gameRenderer.gameRenderState()).tandem$level(this.state);
  }

  public void close() {
    if (this.owned && !this.closed) {
      this.closed = true;
      this.renderer.close();
    }
  }

  public void resize(Minecraft var1) {
    int var2 = var1.getWindow().getWidth();
    int var3 = var1.getWindow().getHeight();
    if (var2 != this.width || var3 != this.height) {
      this.renderer.resize(var2, var3);
      this.width = var2;
      this.height = var3;
    }
  }
}
