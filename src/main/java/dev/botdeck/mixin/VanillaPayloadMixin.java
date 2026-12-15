package dev.botdeck.mixin;

import dev.botdeck.BotDeck;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.BrandPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Connection.class)
public abstract class VanillaPayloadMixin {
  @ModifyVariable(
      method =
          "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;Z)V",
      at = @At("HEAD"),
      argsOnly = true)
  private Packet<?> botdeck$brand(Packet<?> var1) {
    return (Packet<?>)
        (BotDeck.plain((Connection) (Object) this)
                && var1 instanceof ServerboundCustomPayloadPacket var2
                && var2.payload() instanceof BrandPayload
            ? new ServerboundCustomPayloadPacket(new BrandPayload("vanilla"))
            : var1);
  }

  @Inject(
      method =
          "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;Z)V",
      at = @At("HEAD"),
      cancellable = true)
  private void botdeck$outgoing(
      Packet<?> var1, ChannelFutureListener var2, boolean var3, CallbackInfo var4) {
    if (BotDeck.plain((Connection) (Object) this)
        && var1 instanceof ServerboundCustomPayloadPacket var5
        && !(var5.payload() instanceof BrandPayload)
        && !dev.botdeck.Voice.allowed(var5.payload())) {
      var4.cancel();
    }
  }

  @Inject(
      method =
          "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V",
      at = @At("HEAD"),
      cancellable = true)
  private void botdeck$incoming(ChannelHandlerContext var1, Packet<?> var2, CallbackInfo var3) {
    if (BotDeck.plain((Connection) (Object) this)
        && var2 instanceof ClientboundCustomPayloadPacket var4
        && !(var4.payload() instanceof BrandPayload)) {
      dev.botdeck.Voice.receive((Connection) (Object) this, var4.payload());
      var3.cancel();
    }
  }
}
