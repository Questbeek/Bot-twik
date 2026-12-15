package dev.botdeck;

import dev.botdeck.mixin.Actions;
import dev.exocutor.tandem.Session;
import dev.exocutor.tandem.Tandem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

// Owned exclusively by one session, touched only on the client thread.
public final class Automation {
  private final Pulse left = new Pulse(), right = new Pulse();
  private final Refill refill = new Refill();
  private int respawnDelay;
  private boolean remoteShift;
  private LocalPlayer owner;
  private String notice = "";
  private boolean mining, using, leftDown, rightDown, hadTool;
  private int cooldown, miss;

  public String reason = "";

  public boolean owns(boolean use) {
    return use ? using : mining;
  }

  public void merge(LocalPlayer p) {
    if (owner != p || !remoteShift) return;
    Input k = p.input.keyPresses;
    p.input.keyPresses =
        new Input(
            k.forward(),
            k.backward(),
            k.left(),
            k.right(),
            k.jump(),
            k.shift() || remoteShift,
            k.sprint());
  }

  private static boolean bound(Session s, Minecraft mc) {
    return (s == BotDeck.bot || s == BotDeck.primary)
        && !s.closed
        && mc.isSameThread()
        && mc.player != null
        && mc.player == s.player
        && mc.gameMode != null
        && mc.gameMode == s.gameMode
        && mc.level == s.level
        && mc.player.level() == s.level
        && mc.player.connection.getConnection() == s.connection;
  }

  public void release(Session s) {
    release(s, false);
  }

  private void release(Session s, boolean preserveRefill) {
    Minecraft mc = Tandem.client();
    if (bound(s, mc) && owner == mc.player && s.connection.isConnected()) {
      if (mining && s.gameMode.isDestroying()) s.gameMode.stopDestroyBlock();
      if (using && owner.isUsingItem()) s.gameMode.releaseUsingItem(owner);
    }
    if (!preserveRefill) refill.clear();
    remoteShift = false;
    mining = using = leftDown = rightDown = hadTool = false;
    left.reset();
    right.reset();
  }

  public void resetNotice() {
    notice = reason = "";
  }

  public void tick(Session s) {
    Minecraft mc = Tandem.client();
    if (!bound(s, mc)) return;
    try {
      step(s, mc, BotDeck.profile(s));
    } catch (RuntimeException error) {
      Tandem.LOG.error("BotDeck automation suspended", error);
      BotDeck.profile(s).clicking = false;
      reason = notice = "error";
      release(s);
    }
  }

  private static boolean canClick(Session s) {
    var screen = s.gui.screen();
    var p = s.player;
    if (screen instanceof CreativeModeInventoryScreen creative)
      return p.isCreative() && p.containerMenu == creative.getMenu();
    return p.containerMenu == p.inventoryMenu
        && (screen == null
            || screen instanceof Panel
            || screen instanceof ChatScreen
            || screen instanceof InventoryScreen);
  }

  private void step(Session s, Minecraft mc, Settings cfg) {
    LocalPlayer p = s.player;
    if (p != owner) {
      release(s);
      owner = p;
      cooldown = miss = 0;
    }
    if (cooldown > 0) cooldown--;
    if (miss > 0) miss--;
    if (!s.ready()
        || p.isRemoved()
        || (mc.isPaused() && s.connection.isMemoryConnection())
        || !s.level.hasChunkAt(p.blockPosition())) {
      release(s, cfg.clicking && cfg.refill && cfg.right.enabled && !p.isRemoved());
      reason = "waiting";
      return;
    }
    var control = BotDeck.control(s);
    control.tick(s);
    remoteShift = control.shift;
    if (cfg.clicking && cfg.lowHealth && p.getHealth() <= cfg.threshold) {
      release(s);
      if (s == BotDeck.primary) BotDeck.healthExit = s;
      else BotDeck.healthStop();
      return;
    }
    if (p.isDeadOrDying()) {
      if (cfg.respawn && respawnDelay-- <= 0) {
        respawnDelay = 100;
        p.respawn();
      }
      release(s);
      reason = "dead";
      return;
    }
    respawnDelay = 0;
    if (!canClick(s) || p.isSpectator() || p.isHandsBusy()) {
      release(s, cfg.clicking && cfg.refill && cfg.right.enabled && !p.isSpectator());
      reason = "busy";
      return;
    }
    if (cfg.clicking && !notice.equals("empty")
        || notice.equals("empty")
            && (!cfg.clicking
                || !cfg.right.enabled
                || !p.getMainHandItem().isEmpty()
                || !p.getOffhandItem().isEmpty())) notice = "";
    reason = notice;
    boolean l = cfg.clicking && cfg.left.enabled, r = cfg.clicking && cfg.right.enabled;
    if (!r || !cfg.refill) refill.clear();
    if (refill.waitForStack(s)) {
      right.reset();
      rightDown = false;
      reason = "refilling";
      // Do not use an empty hand while a swap is outstanding, but keep LMB independent.
      r = false;
      if (!l) return;
    }
    if (!l && !r) {
      releaseClicks(s);
      if (cfg.clicking) reason = "choose";
      return;
    }
    if (hadTool && p.getMainHandItem().isEmpty()) {
      cfg.clicking = false;
      releaseClicks(s);
      reason = notice = "tool";
      return;
    }
    hadTool = p.getMainHandItem().isDamageableItem();
    if (mining && (!l || !cfg.left.hold)) {
      if (s.gameMode.isDestroying()) s.gameMode.stopDestroyBlock();
      mining = false;
    }
    if (using && (!r || !cfg.right.hold)) {
      if (p.isUsingItem()) s.gameMode.releaseUsingItem(p);
      using = false;
    }
    if (!l) left.reset();
    if (!r) right.reset();
    long now = System.nanoTime();
    int attacks = !l ? 0 : cfg.left.hold ? (leftDown ? 0 : 1) : left.count(now, cfg.left.nanos());
    int uses =
        !r || p.isUsingItem()
            ? 0
            : cfg.right.hold ? (cooldown == 0 ? 1 : 0) : right.count(now, cfg.right.nanos());
    leftDown = l && cfg.left.hold;
    rightDown = r && cfg.right.hold;
    if (p.isUsingItem() || attacks == 0 && uses == 0 && !leftDown) return;
    // Vanilla reads the bound player's hit result and timers from Minecraft.
    // Keep the visible player's fields intact even if an interaction throws.

    Actions a = (Actions) (Object) mc;
    var savedHit = mc.hitResult;
    var savedEntity = mc.crosshairPickEntity;
    int savedDelay = a.botdeck$delay(), savedMiss = a.botdeck$miss();
    try {
      a.botdeck$delay(cooldown);
      a.botdeck$miss(miss);
      for (int step = 0; step < Math.max(1, Math.max(attacks, uses)); step++) {
        if (p.isUsingItem() || !canClick(s) || p.isDeadOrDying() || !s.connection.isConnected())
          break;
        mc.hitResult = p.raycastHitResult(1f, p);
        mc.crosshairPickEntity =
            mc.hitResult instanceof EntityHitResult entity ? entity.getEntity() : null;
        boolean attack = step < attacks;
        boolean instant = attack && a.botdeck$attack();
        if (attack) mining = s.gameMode.isDestroying();
        if (step < uses && !s.gameMode.isDestroying()) {
          if (mc.hitResult.getType() == HitResult.Type.MISS
              && p.getMainHandItem().isEmpty()
              && p.getOffhandItem().isEmpty()) {
            reason = notice = "empty";
            if (step + 1 >= attacks) break;
          } else {
            reason = notice = "";
            refill.before(s, cfg.refill);
            a.botdeck$use();
            using = p.isUsingItem();
            if (cfg.refill && refill.consumed(s)) break;
          }
        }
        if (step == 0 && leftDown && !instant) a.botdeck$mine(true);
        if (hadTool && p.getMainHandItem().isEmpty()) break;
      }
      cooldown = a.botdeck$delay();
      miss = a.botdeck$miss();
    } finally {
      mc.hitResult = savedHit;
      mc.crosshairPickEntity = savedEntity;
      a.botdeck$delay(savedDelay);
      a.botdeck$miss(savedMiss);
    }
  }

  private void releaseClicks(Session s) {
    if (!leftDown && !rightDown && !mining && !using && !hadTool) {
      left.reset();
      right.reset();
      return;
    }
    boolean shift = remoteShift;
    release(s);
    remoteShift = shift;
  }
}
