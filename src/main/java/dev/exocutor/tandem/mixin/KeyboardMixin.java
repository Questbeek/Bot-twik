package dev.exocutor.tandem.mixin;

import dev.exocutor.tandem.Tandem;
import dev.exocutor.tandem.ui.AccountScreen;
import dev.exocutor.tandem.ui.SwitchScreen;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public class KeyboardMixin {
  @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
  private void tandem$key(long var1, int var3, KeyEvent var4, CallbackInfo var5) {
    Minecraft var6 = Minecraft.getInstance();
    if (var3 == 1 && var1 == var6.getWindow().handle()) {
      if (Tandem.CYCLE_KEY.matches(var4)) {
        if (Tandem.cycle()) {
          var5.cancel();
        }
      } else if (Tandem.SWITCH_KEY.matches(var4) && !(var6.gui.screen() instanceof SwitchScreen)) {
        if (var6.gui.screen() == null) {
          var6.gui.setScreen(
              (Screen)
                  (var6.hasControlDown()
                      ? new AccountScreen(null)
                      : new SwitchScreen(var6.options.keyDebugModifier.isDown())));
          var5.cancel();
        }
      }
    }
  }
}
