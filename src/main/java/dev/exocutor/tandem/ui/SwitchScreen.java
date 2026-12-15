package dev.exocutor.tandem.ui;

import dev.exocutor.tandem.Config;
import dev.exocutor.tandem.Session;
import dev.exocutor.tandem.Tandem;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.component.ResolvableProfile;

public final class SwitchScreen extends Screen {
  private static final Identifier SLOT = Identifier.withDefaultNamespace("gamemode_switcher/slot");
  private static final Identifier SELECTION =
      Identifier.withDefaultNamespace("gamemode_switcher/selection");
  private final long opened = System.nanoTime();
  private final boolean holdDebug;
  private List<Session> entries = List.of();
  private int selected;
  private double selectionX;
  private long lastFrame = System.nanoTime();

  public SwitchScreen() {
    this(false);
  }

  public SwitchScreen(boolean var1) {
    super(Component.translatable("tandem.accounts"));
    this.holdDebug = var1;
  }

  protected void init() {
    Tandem.trackCurrent();
    this.entries = Tandem.sessions().stream().filter(Session::ready).toList();
    if (!this.entries.isEmpty()) {
      this.selected =
          Math.max(0, (this.entries.indexOf(Tandem.active()) + 1) % this.entries.size());
    }

    this.selectionX = this.selected * 31;
    int var1 = this.width / 2 - (this.entries.size() * 31 - 5) / 2;

    for (int var2 = 0; var2 < this.entries.size(); var2++) {
      int var3 = var2;
      Button var4 =
          Button.builder(
                  Component.literal(this.entries.get(var2).user.getName()),
                  var2x -> {
                    this.selected = var3;
                    this.commit();
                  })
              .bounds(var1 + var2 * 31, this.height / 2 - 22, 26, 26)
              .build();
      var4.setAlpha(0.0F);
      this.addWidget(var4);
    }

    this.addRenderableWidget(
        Button.builder(
                Component.translatable("tandem.manage"),
                var1x -> this.minecraft.gui.setScreen(new AccountScreen(null)))
            .bounds(this.width / 2 - 70, this.height / 2 + 58, 140, 20)
            .build());
  }

  public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
    int var5 =
        Math.max(
            this.font.width(
                Component.translatable(
                    "tandem.switch_hint",
                    new Object[] {Tandem.SWITCH_KEY.getTranslatedKeyMessage()})),
            this.font.width(Component.translatable("tandem.confirm_hint")));
    int var6 =
        Math.min(
            this.width - 12, Math.max(Math.max(125, this.entries.size() * 31 + 16), var5 + 24));
    if (!this.entries.isEmpty() && this.entries.get(this.selected).server != null) {
      var6 =
          Math.max(
              var6,
              Math.min(
                  this.width - 12,
                  this.font.width(this.entries.get(this.selected).server.ip) + 24));
    }

    var1.fill(
        this.width / 2 - var6 / 2,
        this.height / 2 - 64,
        this.width / 2 + (var6 + 1) / 2,
        this.height / 2 + 44,
        -1072689136);
  }

  public void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
    long var5 = System.nanoTime();
    double var7 = Math.min(0.05, (var5 - this.lastFrame) / 1.0E9);
    this.lastFrame = var5;
    this.selectionX =
        Config.animations
            ? this.selectionX
                + (this.selected * 31 - this.selectionX) * (1.0 - Math.exp(-24.0 * var7))
            : this.selected * 31;
    int var9 =
        Config.animations ? (int) Math.round(5.0 * Math.exp(-(var5 - this.opened) / 7.0E7)) : 0;
    int var10 = this.width / 2 - (this.entries.size() * 31 - 5) / 2;
    int var11 = this.height / 2 - 22 + var9;
    MutableComponent var12 =
        this.entries.isEmpty()
            ? Component.translatable("tandem.no_sessions")
            : Component.literal(this.entries.get(this.selected).user.getName());
    var1.centeredText(this.font, var12, this.width / 2, this.height / 2 - 54, -1);
    if (!this.entries.isEmpty() && this.entries.get(this.selected).server != null) {
      var1.centeredText(
          this.font,
          this.font.plainSubstrByWidth(this.entries.get(this.selected).server.ip, this.width - 36),
          this.width / 2,
          this.height / 2 - 41,
          -5592406);
    }

    for (int var13 = 0; var13 < this.entries.size(); var13++) {
      int var14 = var10 + var13 * 31;
      var1.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT, var14, var11, 26, 26);
      PlayerFaceExtractor.extractRenderState(
          var1,
          ResolvableProfile.createUnresolved(this.entries.get(var13).user.getProfileId()),
          var14 + 5,
          var11 + 5,
          16);
      if (this.entries.get(var13) == Tandem.active()) {
        var1.fill(var14 + 9, var11 + 27, var14 + 17, var11 + 29, -8337807);
      }
    }

    if (!this.entries.isEmpty()) {
      var1.blitSprite(
          RenderPipelines.GUI_TEXTURED,
          SELECTION,
          var10 + (int) Math.round(this.selectionX),
          var11,
          26,
          26);
    }

    var1.centeredText(
        this.font,
        Component.translatable(
            "tandem.switch_hint", new Object[] {Tandem.SWITCH_KEY.getTranslatedKeyMessage()}),
        this.width / 2,
        this.height / 2 + 18,
        -3355444);
    var1.centeredText(
        this.font,
        Component.translatable("tandem.confirm_hint"),
        this.width / 2,
        this.height / 2 + 30,
        -3355444);
    super.extractRenderState(var1, var2, var3, var4);
  }

  private void commit() {
    if (!this.entries.isEmpty()) {
      Tandem.select(this.entries.get(this.selected));
    }

    this.minecraft.gui.setScreen(null);
  }

  public boolean keyPressed(KeyEvent var1) {
    int var2 = var1.key();
    if (!Tandem.SWITCH_KEY.matches(var1) && var2 != 79 && var2 != 80) {
      if (var2 != 40 && var2 != 88) {
        return super.keyPressed(var1);
      } else {
        this.commit();
        return true;
      }
    } else {
      if (!this.entries.isEmpty()) {
        this.selected = Math.floorMod(this.selected + (var2 == 80 ? -1 : 1), this.entries.size());
      }

      return true;
    }
  }

  public boolean keyReleased(KeyEvent var1) {
    if (this.holdDebug && this.minecraft.options.keyDebugModifier.matches(var1)) {
      this.commit();
      return true;
    } else {
      return super.keyReleased(var1);
    }
  }

  public boolean isPauseScreen() {
    return false;
  }
}
