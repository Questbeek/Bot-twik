package dev.botdeck.mixin;

import dev.botdeck.Remote;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class RemoteEvents {
  @Inject(method = "handlePlayerChat", at = @At("TAIL"))
  private void botdeck$message(ClientboundPlayerChatPacket p, CallbackInfo ci) {
    Remote.event((ClientPacketListener) (Object) this, p);
  }

  @Inject(method = "handleDisguisedChat", at = @At("TAIL"))
  private void botdeck$direct(ClientboundDisguisedChatPacket p, CallbackInfo ci) {
    Remote.event((ClientPacketListener) (Object) this, p);
  }

  @Inject(method = "handleSystemChat", at = @At("TAIL"))
  private void botdeck$spawn(ClientboundSystemChatPacket p, CallbackInfo ci) {
    Remote.event((ClientPacketListener) (Object) this, p);
  }

  @Inject(method = "handleDamageEvent", at = @At("TAIL"))
  private void botdeck$damage(ClientboundDamageEventPacket p, CallbackInfo ci) {
    Remote.event((ClientPacketListener) (Object) this, p);
  }

  @Inject(method = "handleSetHealth", at = @At("TAIL"))
  private void botdeck$health(ClientboundSetHealthPacket p, CallbackInfo ci) {
    Remote.event((ClientPacketListener) (Object) this, p);
  }
}
