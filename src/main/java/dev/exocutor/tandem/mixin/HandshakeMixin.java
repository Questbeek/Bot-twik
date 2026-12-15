package dev.exocutor.tandem.mixin;

import dev.exocutor.tandem.Session;
import dev.exocutor.tandem.Tandem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ClientHandshakePacketListenerImpl.class)
public class HandshakeMixin {
  @Redirect(
      method = "authenticateServer",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/client/Minecraft;getUser()Lnet/minecraft/client/User;"))
  private User tandem$authIdentity(Minecraft var1) {
    Session var2 = Tandem.forConnection(((HandshakeAccess) this).tandem$connection());
    return var2 == null ? var1.getUser() : var2.user;
  }
}
