package dev.exocutor.tandem.ui;

import dev.exocutor.tandem.Session;
import dev.exocutor.tandem.Tandem;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ConnectingScreen extends Screen {
  private final Session session;

  public ConnectingScreen(Session var1) {
    super(Component.translatable("connect.connecting"));
    this.session = var1;
  }

  protected void init() {
    this.addRenderableWidget(
        Button.builder(
                Component.translatable("gui.cancel"), var1 -> Tandem.disconnect(this.session))
            .bounds(this.width / 2 - 70, this.height / 2 + 25, 140, 20)
            .build());
  }

  public void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
    super.extractRenderState(var1, var2, var3, var4);
    var1.centeredText(
        this.font,
        Component.translatable("tandem.connecting", new Object[] {this.session.user.getName()}),
        this.width / 2,
        this.height / 2 - 25,
        -1);
    var1.centeredText(
        this.font, this.session.status, this.width / 2, this.height / 2 - 8, -5592406);
  }

  public void onClose() {
    Tandem.disconnect(this.session);
  }

  public boolean isPauseScreen() {
    return false;
  }
}
