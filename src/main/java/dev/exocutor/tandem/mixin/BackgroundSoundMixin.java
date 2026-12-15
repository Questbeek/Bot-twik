package dev.exocutor.tandem.mixin;

import dev.exocutor.tandem.Tandem;
import net.minecraft.client.sounds.SoundEngine.PlayResult;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundManager.class)
public class BackgroundSoundMixin {
  @Inject(
      method =
          "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;",
      at = @At("HEAD"),
      cancellable = true)
  private void tandem$sound(CallbackInfoReturnable<PlayResult> var1) {
    if (Tandem.inBackground()) {
      var1.setReturnValue(PlayResult.NOT_STARTED);
    }
  }
}
