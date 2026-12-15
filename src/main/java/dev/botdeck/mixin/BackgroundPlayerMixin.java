package dev.botdeck.mixin;

import dev.exocutor.tandem.Tandem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public abstract class BackgroundPlayerMixin {
  @Inject(
      method = "aiStep",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/client/player/ClientInput;tick()V",
              shift = At.Shift.AFTER))
  private void botdeck$merge(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
    var s = dev.botdeck.BotDeck.bot;
    if(s==null||s.player!=(Object)this)s=dev.botdeck.BotDeck.primary;
    if (s != null && s.player == (Object) this) s.automation.merge(s.player);
  }

  @Inject(method = "isControlledCamera", at = @At("HEAD"), cancellable = true)
  private void botdeck$simulateBoundPlayer(CallbackInfoReturnable<Boolean> var1) {
    if (Tandem.inBackground() && Minecraft.getInstance().player == (Object) this) {
      var1.setReturnValue(true);
    }
  }
}
