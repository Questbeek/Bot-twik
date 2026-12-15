package dev.exocutor.tandem.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface MinecraftAccess {
  @Mutable
  @Accessor("user")
  void tandem$user(User var1);

  @Mutable
  @Accessor("gui")
  void tandem$gui(Gui var1);

  @Mutable
  @Accessor("profileKeyPairManager")
  void tandem$keys(ProfileKeyPairManager var1);

  @Accessor("pendingConnection")
  void tandem$pending(Connection var1);

  @Mutable
  @Accessor("levelRenderer")
  void tandem$renderer(LevelRenderer var1);

  @Mutable
  @Accessor("levelExtractor")
  void tandem$extractor(LevelExtractor var1);
}
