package dev.exocutor.tandem.mixin;

import dev.exocutor.tandem.Tandem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MinecraftMixin {
  @Inject(
      method = "tick",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/client/multiplayer/ClientLevel;tickEntities()V"))
  private void botdeck$active(CallbackInfo ci) {
    var s=Tandem.active();
    if(s!=null&&(s==dev.botdeck.BotDeck.bot||s==dev.botdeck.BotDeck.primary)) s.automation.tick(s);
  }

  @Inject(method = "tick", at = @At("TAIL"))
  private void tandem$tick(CallbackInfo var1) {
    Tandem.tick();
  }

  @Inject(method = "setLevel", at = @At("HEAD"), cancellable = true)
  private void tandem$backgroundLevel(ClientLevel var1, CallbackInfo var2) {
    if (Tandem.inBackground()) {
      Minecraft var3 = (Minecraft) (Object) this;
      var3.level = var1;
      var3.levelExtractor.setLevel(var1);
      var2.cancel();
    }
  }

  @Inject(method = "setCameraEntity", at = @At("HEAD"), cancellable = true)
  private void tandem$camera(CallbackInfo var1) {
    if (Tandem.inBackground()) {
      var1.cancel();
    }
  }

  @Inject(method = "clearDownloadedResourcePacks", at = @At("HEAD"), cancellable = true)
  private void tandem$packs(CallbackInfo var1) {
    if (Tandem.inBackground()) {
      var1.cancel();
    }
  }

  @Inject(method = "setScreenAndShow", at = @At("HEAD"), cancellable = true)
  private void tandem$backgroundScreen(CallbackInfo var1) {
    if (Tandem.inBackground()) {
      var1.cancel();
    }
  }

  @Inject(method = "clearClientLevel", at = @At("HEAD"), cancellable = true)
  private void tandem$clearBackground(CallbackInfo var1) {
    if (Tandem.inBackground()) {
      Minecraft var2 = (Minecraft) (Object) this;
      var2.level = null;
      var2.player = null;
      var2.gameMode = null;
      var1.cancel();
    }
  }

  @Inject(
      method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V",
      at = @At("HEAD"),
      cancellable = true)
  private void tandem$disconnect(CallbackInfo var1) {
    if (Tandem.inBackground()) {
      var1.cancel();
    } else {
      Tandem.leaveWorld();
    }
  }

  @Inject(method = "disconnectFromWorld", at = @At("HEAD"), cancellable = true)
  private void botdeck$leaveBot(CallbackInfo ci) {
    if (!Tandem.inBackground()
        && dev.botdeck.BotDeck.bot != null
        && Tandem.active() == dev.botdeck.BotDeck.bot
        && dev.botdeck.BotDeck.primary != null
        && dev.botdeck.BotDeck.primary.ready()) {
      dev.botdeck.BotDeck.halt();
      dev.botdeck.BotDeck.stop();
      ci.cancel();
    }
  }

  @Inject(method = "close", at = @At("HEAD"))
  private void tandem$close(CallbackInfo var1) {
    Tandem.closeAll();
  }

  @Inject(method = "onResourceLoadFinished", at = @At("TAIL"))
  private void tandem$reload(CallbackInfo var1) {
    Tandem.reloadRenderContexts();
  }
}
