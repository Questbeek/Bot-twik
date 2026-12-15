package dev.botdeck;

import java.util.function.BiPredicate;

/** One hand, one selected-slot identity. The template survives optimistic swaps. */
final class RefillState<T> {
  static final int SETTLE_TICKS = 4;
  static final int RETRY_TICKS = 8;
  private final BiPredicate<T, T> same;
  private T wanted;
  private int slot = -1, settle, retry;
  private boolean empty;

  RefillState(BiPredicate<T, T> same) { this.same = same; }

  void clear() {
    wanted = null;
    slot = -1;
    settle = retry = 0;
    empty = false;
  }

  // A null actual means the hand is empty; non-block items must still be passed in.
  void observe(int currentSlot, T actual) {
    if (wanted == null) return;
    if (slot != currentSlot || (actual != null && !same.test(wanted, actual))) {
      clear();
      return;
    }
    empty = actual == null;
  }

  // Arm only from an actual use attempt, never from an initially empty hand.
  void arm(int currentSlot, T template) {
    if (wanted != null && slot == currentSlot && same.test(wanted, template)) return;
    clear();
    slot = currentSlot;
    wanted = template;
  }

  void tick() {
    if (settle > 0) settle--;
    if (retry > 0) retry--;
  }

  boolean waiting() { return wanted != null && (empty || settle > 0); }
  boolean canSwap() { return wanted != null && empty && retry == 0; }
  T wanted() { return wanted; }
  int slot() { return slot; }

  void swapped() {
    settle = SETTLE_TICKS;
    retry = RETRY_TICKS;
  }
}
