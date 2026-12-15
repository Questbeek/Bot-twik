package dev.botdeck;

/** Runs without Minecraft or Fabric. Tests the actual state machine used by Refill. */
public final class RefillStateTest {
  private static int checks;
  private static void check(boolean value, String message) {
    checks++;
    if (!value) throw new AssertionError(message);
  }
  private static RefillState<String> hand() { return new RefillState<>(String::equals); }
  private static void ticks(RefillState<String> hand, int n) {
    for (int i = 0; i < n; i++) hand.tick();
  }
  public static void main(String[] args) {
    var main = hand();
    var off = hand();
    main.observe(2, null);
    check(!main.waiting(), "initially empty hand is not armed");
    main.arm(2, "oak");
    main.observe(2, "oak");
    check(!main.waiting(), "use did not consume last item immediately");
    main.tick();
    main.observe(2, null);
    check(main.waiting() && main.canSwap(), "delayed consumption");
    off.arm(40, "birch");
    off.observe(40, null);
    check(main.canSwap() && off.canSwap(), "both hands pending independently");
    main.swapped();
    main.observe(2, "oak");
    check(main.waiting() && off.canSwap(), "optimistic main swap does not erase offhand");
    ticks(main, 3);
    check(main.waiting(), "wait for settle");
    main.tick();
    check(!main.waiting(), "resume after settle");
    main.observe(2, null);
    check(main.waiting() && !main.canSwap(), "late rollback remains armed, retry throttled");
    ticks(main, 4);
    check(main.canSwap(), "retry permitted after cooldown");
    main.swapped();
    main.observe(2, "oak");
    ticks(main, 8);
    check(!main.waiting(), "retry succeeds");
    main.observe(2, null);
    check(main.canSwap(), "can refill again");
    for (int cycle = 0; cycle < 1000; cycle++) {
      main.swapped();
      main.observe(2, "oak");
      ticks(main, 8);
      check(!main.waiting(), "resume cycle " + cycle);
      main.arm(2, "oak");
      main.observe(2, null);
      check(main.canSwap(), "next cycle " + cycle);
    }
    check(off.waiting() && off.wanted().equals("birch"), "offhand retained during main cycles");
    for (int i = 0; i < 100; i++) {
      off.tick();
      check(off.canSwap(), "no stock: retain request until new stock appears");
    }
    off.swapped();
    off.observe(40, null);
    ticks(off, 8);
    check(off.canSwap(), "rejected swap with no prediction");
    main.observe(3, null);
    check(!main.waiting() && main.wanted() == null, "selected slot changed");
    check(off.waiting(), "offhand unaffected by main slot change");
    off.observe(40, "axe");
    check(!off.waiting() && off.wanted() == null, "different item cancels");
    main.arm(3, "spruce");
    main.observe(3, null);
    main.clear();
    check(!main.waiting() && !main.canSwap(), "stop clears pending");
    var otherProfile = hand();
    main.arm(3, "spruce");
    main.observe(3, null);
    check(main.waiting() && !otherProfile.waiting(), "separate profiles");
    System.out.println("RefillState: " + checks + " checks passed");
  }
}
