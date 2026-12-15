package dev.botdeck.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Minecraft.class)
public interface Actions {
  @Invoker("startAttack")
  boolean botdeck$attack();

  @Invoker("continueAttack")
  void botdeck$mine(boolean down);

  @Invoker("startUseItem")
  void botdeck$use();

  @Accessor("rightClickDelay")
  int botdeck$delay();

  @Accessor("rightClickDelay")
  void botdeck$delay(int value);

  @Accessor("missTime")
  int botdeck$miss();

  @Accessor("missTime")
  void botdeck$miss(int value);
}
