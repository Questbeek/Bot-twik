package dev.exocutor.tandem.ui;

import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

public final class PasswordScreen extends Screen {
  private final Screen parent;
  private final CompletableFuture<String> result;

  public PasswordScreen(Screen var1, CompletableFuture<String> var2) {
    super(Component.translatable("tandem.vault_password"));
    this.parent = var1;
    this.result = var2;
  }

  protected void init() {
    EditBox var1 =
        (EditBox)
            this.addRenderableWidget(
                new EditBox(
                    this.font, this.width / 2 - 100, this.height / 2 - 10, 200, 20, this.title));
    var1.addFormatter(
        (var0, var1x) -> FormattedCharSequence.forward("*".repeat(var0.length()), Style.EMPTY));
    this.addRenderableWidget(
        Button.builder(
                Component.translatable("gui.continue"),
                var2 -> {
                  this.result.complete(var1.getValue());
                  var1.setValue("");
                  this.minecraft.gui.setScreen(this.parent);
                })
            .bounds(this.width / 2 - 100, this.height / 2 + 20, 98, 20)
            .build());
    this.addRenderableWidget(
        Button.builder(Component.translatable("gui.cancel"), var1x -> this.onClose())
            .bounds(this.width / 2 + 2, this.height / 2 + 20, 98, 20)
            .build());
    this.setInitialFocus(var1);
  }

  public void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
    super.extractRenderState(var1, var2, var3, var4);
    var1.centeredText(this.font, this.title, this.width / 2, this.height / 2 - 35, -1);
  }

  public void onClose() {
    this.result.cancel(false);
    this.minecraft.gui.setScreen(this.parent);
  }

  public boolean isPauseScreen() {
    return false;
  }
}
