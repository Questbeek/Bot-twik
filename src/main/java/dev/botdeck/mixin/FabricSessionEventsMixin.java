package dev.botdeck.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.botdeck.BotDeck;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Init;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Join;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.fabricmc.fabric.impl.networking.client.ClientPlayNetworkAddon", remap = false)
public abstract class FabricSessionEventsMixin {
  @WrapOperation(
      method = "invokeInitEvent",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/fabricmc/fabric/api/client/networking/v1/ClientPlayConnectionEvents$Init;onPlayInit(Lnet/minecraft/client/multiplayer/ClientPacketListener;Lnet/minecraft/client/Minecraft;)V"))
  private void botdeck$init(
      Init var1, ClientPacketListener var2, Minecraft var3, Operation<Void> var4) {
    if (!BotDeck.plain(var2.getConnection())) {
      var4.call(new Object[] {var1, var2, var3});
    }
  }

  @WrapOperation(
      method = "onServerReady",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/fabricmc/fabric/api/client/networking/v1/ClientPlayConnectionEvents$Join;onPlayReady(Lnet/minecraft/client/multiplayer/ClientPacketListener;Lnet/fabricmc/fabric/api/networking/v1/PacketSender;Lnet/minecraft/client/Minecraft;)V"))
  private void botdeck$join(
      Join var1,
      ClientPacketListener var2,
      PacketSender var3,
      Minecraft var4,
      Operation<Void> var5) {
    if (!BotDeck.plain(var2.getConnection())) {
      var5.call(new Object[] {var1, var2, var3, var4});
    }
  }

  @WrapOperation(
      method = "invokeDisconnectEvent",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/fabricmc/fabric/api/client/networking/v1/ClientPlayConnectionEvents$Disconnect;onPlayDisconnect(Lnet/minecraft/client/multiplayer/ClientPacketListener;Lnet/minecraft/client/Minecraft;)V"))
  private void botdeck$disconnect(
      Disconnect var1, ClientPacketListener var2, Minecraft var3, Operation<Void> var4) {
    if (!BotDeck.plain(var2.getConnection())) {
      var4.call(new Object[] {var1, var2, var3});
    }
  }
}
