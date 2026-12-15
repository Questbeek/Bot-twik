package dev.exocutor.tandem.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.exocutor.tandem.Tandem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ClientPacketListener.class)
public class RespawnMixin {
  @WrapMethod(method = "handleRespawn")
  private void tandem$keepExperience(ClientboundRespawnPacket var1, Operation<Void> var2) {
    Minecraft var3 = Minecraft.getInstance();
    if (var3.isSameThread()
        && Tandem.forConnection(((CommonListenerAccess) this).tandem$connection()) != null) {
      LocalPlayer var4 = var3.player;
      var2.call(new Object[] {var1});
      if (var1.shouldKeep((byte) 2) && var4 != null && var3.player != null && var4 != var3.player) {
        var3.player.setExperienceValues(
            var4.experienceProgress, var4.totalExperience, var4.experienceLevel);
      }
    } else {
      var2.call(new Object[] {var1});
    }
  }
}
