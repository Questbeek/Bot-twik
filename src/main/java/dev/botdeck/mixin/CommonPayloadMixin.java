package dev.botdeck.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.botdeck.BotDeck;
import dev.exocutor.tandem.mixin.CommonListenerAccess;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.BrandPayload;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class CommonPayloadMixin {
  @WrapMethod(
      method =
          "handleCustomPayload(Lnet/minecraft/network/protocol/common/ClientboundCustomPayloadPacket;)V")
  private void botdeck$payload(ClientboundCustomPayloadPacket var1, Operation<Void> var2) {
    if (!BotDeck.plain(((CommonListenerAccess) this).tandem$connection())
        || var1.payload() instanceof BrandPayload) {
      var2.call(new Object[] {var1});
    }
  }
}
