package dev.exocutor.tandem.mixin;

import dev.exocutor.tandem.Session;
import dev.exocutor.tandem.Tandem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.common.ClientboundResourcePackPopPacket;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket.Action;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public class ResourcePackMixin {
  @Inject(method = "handleResourcePackPush", at = @At("HEAD"), cancellable = true)
  private void tandem$push(ClientboundResourcePackPushPacket var1, CallbackInfo var2) {
    ClientCommonPacketListenerImpl var3 = (ClientCommonPacketListenerImpl) (Object) this;
    Session var4 = Tandem.forConnection(((CommonListenerAccess) this).tandem$connection());
    if (var4 != null) {
      PacketUtils.ensureRunningOnSameThread(var1, var3, Minecraft.getInstance().packetProcessor());
      if (var4 == dev.botdeck.BotDeck.bot) {
        var4.connection.send(new ServerboundResourcePackPacket(var1.id(), Action.DECLINED));
        if (var1.required()) {
          MutableComponent var5 = Component.translatable("tandem.required_pack");
          Tandem.reportStatus(var5);
          var4.connection.disconnect(var5);
        }

        var2.cancel();
      }
    }
  }

  @Inject(method = "handleResourcePackPop", at = @At("HEAD"), cancellable = true)
  private void tandem$pop(ClientboundResourcePackPopPacket var1, CallbackInfo var2) {
    Session var3 = Tandem.forConnection(((CommonListenerAccess) this).tandem$connection());
    if (var3 != null) {
      PacketUtils.ensureRunningOnSameThread(
          var1,
          (ClientCommonPacketListenerImpl) (Object) this,
          Minecraft.getInstance().packetProcessor());
      if (var3 == dev.botdeck.BotDeck.bot) {
        var2.cancel();
      }
    }
  }
}
