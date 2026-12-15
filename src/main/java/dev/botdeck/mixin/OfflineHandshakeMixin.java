package dev.botdeck.mixin;

import dev.botdeck.BotDeck;
import dev.exocutor.tandem.Session;
import dev.exocutor.tandem.Tandem;
import dev.exocutor.tandem.mixin.HandshakeAccess;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.login.ClientboundCustomQueryPacket;
import net.minecraft.network.protocol.login.ClientboundHelloPacket;
import net.minecraft.network.protocol.login.ServerboundCustomQueryAnswerPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientHandshakePacketListenerImpl.class, priority = 1500)
public abstract class OfflineHandshakeMixin {
  @Inject(method = "handleHello", at = @At("HEAD"), cancellable = true)
  private void botdeck$online(ClientboundHelloPacket var1, CallbackInfo var2) {
    Connection var3 = ((HandshakeAccess) this).tandem$connection();
    if (BotDeck.plain(var3)) {
      var3.disconnect(Component.translatable("botdeck.license"));
      var2.cancel();
    }
  }

  @Inject(method = "handleCustomQuery", at = @At("HEAD"), cancellable = true)
  private void botdeck$query(ClientboundCustomQueryPacket var1, CallbackInfo var2) {
    Connection var3 = ((HandshakeAccess) this).tandem$connection();
    if (BotDeck.plain(var3)) {
      var3.send(new ServerboundCustomQueryAnswerPacket(var1.transactionId(), null));
      var2.cancel();
    }
  }

  @Inject(method = "onDisconnect", at = @At("HEAD"), cancellable = true)
  private void botdeck$disconnected(DisconnectionDetails var1, CallbackInfo var2) {
    Session var3 = Tandem.forConnection(((HandshakeAccess) this).tandem$connection());
    if (var3 != null) {
      Tandem.scheduleDisconnect(var3, var1.reason());
      var2.cancel();
    }
  }
}
