package dev.exocutor.tandem.mixin;

import dev.exocutor.tandem.Session;
import dev.exocutor.tandem.Tandem;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.DisconnectionDetails;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public class DisconnectMixin {
  @Inject(method = "onDisconnect", at = @At("HEAD"), cancellable = true)
  private void tandem$disconnect(DisconnectionDetails var1, CallbackInfo var2) {
    Session var3 = Tandem.forConnection(((CommonListenerAccess) this).tandem$connection());
    // Let vanilla display its usual disconnect screen and run leaveWorld.
    if (var3 != null && var3 == Tandem.active() && var3 == dev.botdeck.BotDeck.primary) return;
    if (var3 != null) {
      var3.status = var1.reason().getString();
      Tandem.reportStatus(var1.reason());
      Tandem.scheduleDisconnect(var3, var1.reason());
      var2.cancel();
    }
  }
}
