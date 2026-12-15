package dev.botdeck;

import static dev.botdeck.BotDeck.*;

import dev.exocutor.tandem.Session;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.Minecart;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.*;

public final class Remote {
  static final Remote main = new Remote(true), alt = new Remote(false);
  final boolean isMain;
  Session bot;
  Settings settings;

  private Remote(boolean isMain) {
    this.isMain = isMain;
  }

  private void bind(Session s) {
    bot = s;
    settings = profile(s);
  }

  String playing() {
    return isMain ? MainVoice.playing() : Voice.playing();
  }

  boolean available() {
    return isMain ? MainVoice.available() : Voice.available();
  }

  String state() {
    return isMain ? MainVoice.state : Voice.state;
  }

  boolean play(String name) {
    return isMain ? MainVoice.play(name) : Voice.play(name);
  }

  void mute() {
    if (isMain) MainVoice.close();
    else Voice.close();
  }

  UUID owner;
  boolean shift;
  int revision;
  private final Map<UUID, Long> throttle = new HashMap<>();
  private final String far = "Не достаю лапками D;", fail = "Не получилось D;";
  private int last = -1, wait, pendingTicks;
  private long nextMessage, saveAt;
  private boolean dead;
  private String pending, pendingGroup;
  private UUID requester;
  private Entity target;
  private String action;

  void reset() {
    shift = false;
    requester = null;
    target = null;
    action = null;
  }

  void close() {
    reset();
    mute();
    bot = null;
    settings = null;
    dead = false;
    pending = null;
    throttle.clear();
    nextMessage = 0;
    if (saveAt != 0) {
      save();
      saveAt = 0;
    }
  }

  private boolean authorized(UUID id) {
    return Commands.permitted(settings, owner, bot.player.getUUID(), id);
  }

  private void reply(UUID id, String msg) {
    if (!authorized(id)) return;
    var n = bot.player.connection.getPlayerInfo(id);
    if (n != null && n.getProfile().name().matches("[A-Za-z0-9_]{3,16}"))
      bot.player.connection.sendCommand("msg " + n.getProfile().name() + " " + msg);
  }

  public static void event(ClientPacketListener listener, Object packet) {
    Session s = dev.exocutor.tandem.Tandem.forConnection(listener.getConnection());
    if (s == null || s != primary && s != BotDeck.bot) return;
    Remote r = control(s);
    r.bind(s);
    r.receive(listener, packet);
  }

  private void receive(ClientPacketListener listener, Object packet) {
    if (bot == null
        || !bot.ready()
        || bot.player.connection != listener
        || !dev.exocutor.tandem.Tandem.client().isSameThread()) return;
    try {
      if (packet instanceof ClientboundDamageEventPacket p) {
        hurt(p);
        return;
      }
      if (packet instanceof ClientboundSetHealthPacket h) {
        if (h.getHealth() <= 0) death();
        return;
      }
      if (!settings.remote) return;
      if (packet instanceof ClientboundSystemChatPacket p) {
        if ("point".equals(action)
            && p.content().getContents() instanceof TranslatableContents text
            && text.getKey().equals("block.minecraft.set_spawn"))
          complete("Ура, теперь у меня есть кроватка!");
        return;
      }
      if (packet instanceof ClientboundPlayerChatPacket p
          && p.chatType().chatType().is(ChatType.MSG_COMMAND_INCOMING)) {
        if (authorized(p.sender())) message(p.sender(), p.body().content());
      } else if (packet instanceof ClientboundDisguisedChatPacket p
          && p.chatType().chatType().is(ChatType.MSG_COMMAND_INCOMING)) {
        var name = p.chatType().name();
        if (name.getStyle().getHoverEvent() instanceof HoverEvent.ShowEntity h
            && h.entity().type == net.minecraft.world.entity.EntityTypes.PLAYER) {
          var id = h.entity().uuid;
          var info = listener.getPlayerInfo(id);
          if (info != null && authorized(id) && name.getString().equals(info.getProfile().name()))
            message(id, p.message().getString());
        }
      }
    } catch (RuntimeException e) {
      dev.exocutor.tandem.Tandem.LOG.warn("BotDeck event ignored", e);
    }
  }

  private void message(UUID id, String input) {
    var info = bot.player.connection.getPlayerInfo(id);
    if (info == null || input.length() > 256 || input.isBlank()) return;
    long now = System.nanoTime();
    if (now < nextMessage || now < throttle.getOrDefault(id, 0L)) return;
    String cmd = input.trim().toLowerCase(Locale.ROOT);
    if ((cmd.equals("meow") || cmd.equals("myr")) && playing() != null) return;
    nextMessage = now + 200000000L;
    throttle.put(id, now + 500000000L);
    if (cmd.equals("clicker") || cmd.startsWith("clicker-")) {
      String result = Commands.click(settings, cmd);
      if (!result.equals(Commands.invalid)) {
        revision++;
        saveAt = now + 1000000000L;
      }
      reply(id, result);
      return;
    }
    switch (cmd) {
      case "shift-on", "shift-off" -> {
        if (bot.player.isDeadOrDying()) {
          reply(id, fail);
          return;
        }
        shift = cmd.equals("shift-on");
        reply(id, shift ? "Присел :3" : "Встал!");
      }
      case "meow", "myr" -> {
        if (play(cmd)) reply(id, cmd.equals("meow") ? "Мяв! :3" : "Мрррр~");
        else if (playing() == null) reply(id, "Мой мяв потерялся D;");
      }
      case "sit", "mount-cart", "mount-boat", "point" -> {
        if (cmd.equals("sit")) {
          if (id.equals(requester) && "sit".equals(action)) return;
          if (seated(bot, id)) {
            reply(id, "Я уже на тебе :3");
            return;
          }
          if (bot.player.isPassenger()) {
            reply(id, "Я уже сижу :3");
            return;
          }
        }
        if (requester != null
            || bot.player.isDeadOrDying()
            || bot.player.isPassenger()
            || bot.player.isSpectator()
            || bot.player.isShiftKeyDown()) {
          reply(id, fail);
          return;
        }
        if (cmd.equals("point")) bed(id);
        else ride(id, cmd);
      }
      default -> {
        if (cmd.matches("(clicker|sit|point|mount|shift|myr|meow)([- ].*)?")) {
          reply(id, Commands.invalid);
          return;
        }
        if (input.startsWith("Я сижу, но")
            || Arrays.asList(Replies.lines).contains(input)
            || input.endsWith(" D;")
            || input.endsWith(":3")
            || input.startsWith("Автокликер ")
            || List.of("Встал!", "Поплыли!", "Ура, теперь у меня есть кроватка!").contains(input))
          return;
        int i = ThreadLocalRandom.current().nextInt(Replies.lines.length - 1);
        if (i >= last && last >= 0) i++;
        last = i;
        reply(id, Replies.lines[i]);
      }
    }
  }

  private void expect(UUID id, String cmd, Entity e) {
    requester = id;
    action = cmd;
    target = e;
    wait = cmd.equals("sit") ? 120 : 60;
  }

  private void complete(String msg) {
    var id = requester;
    requester = null;
    target = null;
    action = null;
    reply(id, msg);
  }

  private void ride(UUID id, String cmd) {
    var p = bot.player;
    boolean sit = cmd.equals("sit"), boat = cmd.equals("mount-boat");
    var candidates =
        bot.level.getEntities(
            p,
            p.getBoundingBox().inflate(p.entityInteractionRange() + 1),
            e ->
                e.isAlive()
                    && (sit
                        ? e instanceof Player && e.getUUID().equals(id)
                        : boat
                            ? e instanceof AbstractBoat b && b.hasEnoughSpaceFor(p)
                            : e instanceof Minecart && !e.isVehicle()));
    candidates.sort(Comparator.comparingDouble(e -> p.distanceToSqr(e)));
    for (Entity e : candidates) {
      if (!p.isWithinEntityInteractionRange(e, 0)) continue;
      p.lookAt(Anchor.EYES, e.getBoundingBox().getCenter());
      if (p.raycastHitResult(1f, p) instanceof EntityHitResult hit && hit.getEntity() == e) {
        expect(id, cmd, e);
        bot.gameMode.interact(p, e, hit, InteractionHand.MAIN_HAND);
        return;
      }
    }
    reply(
        id,
        sit
            ? "Подойди ближе, у меня лапки D;"
            : !candidates.isEmpty() ? far : boat ? "Лодочки рядом нет D;" : "А где мой поезд? D;");
  }

  private void bed(UUID id) {
    var p = bot.player;
    var l = bot.level;
    int r = (int) Math.ceil(Math.min(10, p.blockInteractionRange())) + 1;
    var beds = new ArrayList<BlockPos>();
    for (var pos :
        BlockPos.betweenClosed(
            p.blockPosition().offset(-r, -r, -r), p.blockPosition().offset(r, r, r))) {
      if (p.isWithinBlockInteractionRange(pos, 0)
          && l.getBlockState(pos).getBlock() instanceof BedBlock) beds.add(pos.immutable());
    }
    beds.sort(
        Comparator.comparingDouble(pos -> p.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos))));
    for (var pos : beds) {
      var state = l.getBlockState(pos);
      var bed = (BedBlock) state.getBlock();
      var head =
          state.getValue(BedBlock.PART) == BedPart.HEAD
              ? pos
              : pos.relative(state.getValue(BedBlock.FACING));
      var rule = bed.getBedRule(l, head);
      if (rule.destroyOnUse()
          || rule.destroyOnLeave()
          || !rule.canSetSpawn(l)
          || bed.getBedRule(l, pos).destroyOnUse()) {
        reply(id, "Я не хочу взрываться D;");
        return;
      }
      if (state.getValue(BedBlock.OCCUPIED) || !l.getBlockState(head).is(bed)) continue;
      p.lookAt(Anchor.EYES, Vec3.atCenterOf(pos).add(0, -.24, 0));
      if (p.raycastHitResult(1f, p) instanceof BlockHitResult b
          && b.getType() == HitResult.Type.BLOCK
          && b.getBlockPos().equals(pos)) {
        expect(id, "point", null);
        bot.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, b);
        return;
      }
    }
    reply(id, beds.isEmpty() ? "А где моя кроватка? D;" : far);
  }

  private void hurt(ClientboundDamageEventPacket p) {
    if (p.entityId() != bot.player.getId()
        || !settings.damage
        || !settings.emotions
        || dead
        || playing() != null
        || pending != null) return;
    var key = p.sourceType().unwrapKey().orElse(null);
    if (key == null) return;
    String type = key.identifier().toString();
    var src = p.getSource(bot.level);
    boolean direct =
        Set.of("minecraft:player_attack", "minecraft:mace_smash", "minecraft:spear").contains(type)
            && src.getDirectEntity() instanceof Player player
            && player != bot.player
            && src.getEntity() == player;
    if (!direct
        && (type.equals("minecraft:player_attack")
            || type.equals("minecraft:mace_smash")
            || type.equals("minecraft:spear") && src.getEntity() == null)) return;
    pendingGroup = direct ? "direct" : Damage.group(type);
    if (!settings.reactions.contains(pendingGroup)
        || !direct && settings.reactions.contains("!" + type)
        || !available()) return;
    pending = direct ? "angry" : "surprised";
    pendingTicks = 2;
  }

  private void death() {
    if (dead) return;
    dead = true;
    if (settings.emotions && settings.sad) {
      pending = null;
      play("sad");
    }
    if (requester != null) complete(fail);
    reset();
  }

  // Match the actual passenger chain. A shared root alone could be two people in one boat.
  private boolean riding(Entity passenger, UUID expected) {
    if (passenger == null) return false;
    Entity seat = passenger.getVehicle();
    for (int i = 0; i < 32 && seat != null; i++, seat = seat.getVehicle()) {
      if (seat instanceof Player && expected.equals(seat.getUUID())) return true;
    }
    return false;
  }

  private boolean seated(Session s, UUID id) {
    if (riding(s.player, id)) return true;
    Session view = isMain ? BotDeck.bot : primary;
    if (view == null || view == s || !view.ready() || view.level.dimension() != s.level.dimension())
      return false;
    if (s.connection.isMemoryConnection() != view.connection.isMemoryConnection()) return false;
    if (!s.connection.isMemoryConnection()
        && (view.server == null
            || s.server == null
            || !view.server.ip.equalsIgnoreCase(s.server.ip))) return false;
    Entity observed = view.level.getEntity(s.player.getUUID());
    return observed instanceof Player
        && observed.getId() == s.player.getId()
        && riding(observed, id);
  }

  void tick(Session s) {
    bind(s);
    if (isMain) MainVoice.tick(s);
    else Voice.tick(s);
    if (saveAt != 0 && System.nanoTime() >= saveAt) {
      saveAt = 0;
      save();
    }
    if (s.player.isDeadOrDying()) death();
    else dead = false;
    if (pending != null && (--pendingTicks <= 0 || playing() != null)) {
      if (settings.damage && settings.emotions && settings.reactions.contains(pendingGroup))
        play(pending);
      pending = null;
    }
    if (!settings.remote) {
      reset();
      return;
    }
    if (requester == null) return;
    if (!authorized(requester)) {
      reset();
      return;
    }
    if (target != null
        && ("sit".equals(action) ? seated(s, requester) : s.player.getVehicle() == target)) {
      if (action.equals("sit") && settings.happy && settings.emotions) play("happy");
      complete(
          action.equals("sit")
              ? "Ура, покатай меня :3"
              : action.equals("mount-cart") ? "Ту-ту! :3" : "Поплыли!");
    } else if (--wait <= 0) {
      if ("sit".equals(action)) {
        if (s.player.isPassenger()) {
          complete("Я сижу, но не вижу на ком :3");
        } else complete("Не смог подтвердить посадку D;");
        return;
      }
      complete("point".equals(action) ? "Не удалось подтвердить точку возрождения D;" : fail);
    }
  }
}
