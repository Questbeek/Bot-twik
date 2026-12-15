package dev.botdeck;

import dev.exocutor.tandem.Session;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.*;

// Each Automation owns its own pair of hand trackers. All calls are on the client thread.
final class Refill {
  private final RefillState<ItemStack> main = new RefillState<>(ItemStack::isSameItemSameComponents);
  private final RefillState<ItemStack> off = new RefillState<>(ItemStack::isSameItemSameComponents);
  private boolean preferOff;

  void clear() {
    main.clear();
    off.clear();
    preferOff = false;
  }

  private static ItemStack actual(ItemStack stack) {
    return stack.isEmpty() ? null : stack;
  }

  private void observe(Session s) {
    var p = s.player;
    main.observe(p.getInventory().getSelectedSlot(), actual(p.getMainHandItem()));
    off.observe(Inventory.SLOT_OFFHAND, actual(p.getOffhandItem()));
  }

  private static void arm(RefillState<ItemStack> hand, int slot, ItemStack stack) {
    if (!stack.isEmpty() && stack.getItem() instanceof BlockItem) {
      // The stack is mutable; its item/components, not its count, identify the refill.
      hand.arm(slot, stack.copy());
    }
  }

  void before(Session s, boolean enabled) {
    if (!enabled) return;
    observe(s);
    var p = s.player;
    arm(main, p.getInventory().getSelectedSlot(), p.getMainHandItem());
    arm(off, Inventory.SLOT_OFFHAND, p.getOffhandItem());
  }

  boolean consumed(Session s) {
    observe(s);
    return pending();
  }

  boolean pending() {
    return main.waiting() || off.waiting();
  }

  boolean waitForStack(Session s) {
    main.tick();
    off.tick();
    observe(s);
    if (!pending()) return false;
    var p = s.player;
    if (p.containerMenu != p.inventoryMenu || !p.inventoryMenu.getCarried().isEmpty()) return true;
    // At most one vanilla inventory swap per tick. Alternate priority if both hands need stock.
    // If one hand has no matching stock, the other can still be replenished.
    if (preferOff ? (swap(s, off) || swap(s, main)) : (swap(s, main) || swap(s, off))) {
      preferOff = !preferOff;
    }
    return true;
  }

  private static boolean swap(Session s, RefillState<ItemStack> hand) {
    if (!hand.canSwap()) return false;
    var p = s.player;
    var inv = p.getInventory();
    for (int i = 9; i < 45; i++) {
      int index = i < 36 ? i : i - 36;
      var stack = inv.getItem(index);
      if (index == inv.getSelectedSlot() || stack.isEmpty()
          || !ItemStack.isSameItemSameComponents(hand.wanted(), stack)) continue;
      // Vanilla handles local prediction and server reconciliation. Keep the template armed
      // even after the hand appears full, so later server rollbacks can be retried.
      s.gameMode.handleContainerInput(p.inventoryMenu.containerId, i, hand.slot(), ContainerInput.SWAP, p);
      hand.swapped();
      return true;
    }
    return false;
  }
}
