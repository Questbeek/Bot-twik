package dev.botdeck.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.botdeck.BotDeck;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
abstract class ManualInputMixin {
  // Only mask the automatic pause decision. Leave Esc and the saved option alone.
  @WrapOperation(
      method = "pauseIfInactive",
      at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;pauseOnLostFocus:Z"))
  private boolean botdeck$keepRunning(
      net.minecraft.client.Options options, Operation<Boolean> original) {
    return original.call(options) && !BotDeck.backgroundClicks();
  }

  @WrapOperation(
      method = "handleKeybinds",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;continueAttack(Z)V"))
  private void botdeck$manualMine(Minecraft client, boolean down, Operation<Void> original) {
    if (!BotDeck.owns(false)) original.call(client, down);
  }

  @WrapOperation(
      method = "handleKeybinds",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;releaseUsingItem(Lnet/minecraft/world/entity/player/Player;)V"))
  private void botdeck$manualRelease(
      MultiPlayerGameMode mode, Player player, Operation<Void> original) {
    if (!BotDeck.owns(true)) original.call(mode, player);
  }
}
