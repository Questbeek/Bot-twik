package dev.exocutor.tandem;

import com.mojang.logging.LogUtils;
import dev.botdeck.BotDeck;
import dev.exocutor.tandem.api.AccountProvider;
import dev.exocutor.tandem.api.TandemApi;
import dev.exocutor.tandem.mixin.ClientListenerAccess;
import dev.exocutor.tandem.mixin.CommonListenerAccess;
import dev.exocutor.tandem.mixin.GuiAccess;
import dev.exocutor.tandem.mixin.HandshakeAccess;
import dev.exocutor.tandem.mixin.MinecraftAccess;
import dev.exocutor.tandem.ui.AccountScreen;
import dev.exocutor.tandem.ui.ConnectingScreen;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.ServiceLoader;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ResolvedServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.resources.server.ServerPackManager.PackPromptStatus;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.login.LoginProtocols;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.util.Util;
import org.slf4j.Logger;

public final class Tandem {
  public static final Logger LOG = LogUtils.getLogger();
  public static final KeyMapping SWITCH_KEY =
      new KeyMapping(
          "key.tandem.switch",
          63,
          Category.register(Identifier.fromNamespaceAndPath("tandem", "players")));
  public static final KeyMapping CYCLE_KEY =
      new KeyMapping("key.tandem.cycle", 29, SWITCH_KEY.getCategory());
  private static final List<Session> SESSIONS = new ArrayList<>();
  private static final Map<Connection, Session> CONNECTIONS = new ConcurrentHashMap<>();
  private static Session active;
  private static Session context;
  // The title screen and the multiplayer browser have no LocalPlayer. They still
  // own the launcher identity, HUD, level renderer and (during login) a pending connection.
  private static Session menu;

  private static Session foreground() {
    if (active != null) return active;
    Minecraft mc = client();
    if (menu == null || menu.gui != mc.gui) {
      menu =
          new Session(
              mc.getUser(), mc.gui, mc.getProfileKeyPairManager(), null, RenderContext.current(mc));
      menu.viewDistance = 0;
    }
    return menu;
  }

  private static boolean initialized;
  private static boolean clientInitialized;
  private static boolean closing;
  private static User launcherUser;
  private static ProfileKeyPairManager launcherKeys;
  private static RenderContext baseRender;
  private static final Queue<Runnable> pendingDisconnects = new ConcurrentLinkedQueue<>();
  private static Component lastStatus = Component.empty();

  public static void reportStatus(Component var0) {
    lastStatus = var0;
  }

  public static Component takeStatus() {
    Component var0 = lastStatus;
    lastStatus = Component.empty();
    return var0;
  }

  public static Minecraft client() {
    return Minecraft.getInstance();
  }

  public static Session active() {
    return active;
  }

  public static List<Session> sessions() {
    return List.copyOf(SESSIONS);
  }

  public static Session forConnection(Connection var0) {
    return CONNECTIONS.get(var0);
  }

  public static boolean inBackground() {
    return context != null && context != active && client().isSameThread();
  }

  public static void init() {
    initialized = true;
  }

  private static void initializeClient() {
    if (!clientInitialized) {
      clientInitialized = true;
      Config.load();
      ServiceLoader.load(AccountProvider.class).forEach(TandemApi::register);
    }
  }

  private static void capture(Session var0) {
    Minecraft var1 = client();
    var0.level = var1.level;
    var0.player = var1.player;
    var0.gameMode = var1.gameMode;
    if (var0.player != null) {
      var0.viewDistance = ((ClientListenerAccess) var0.player.connection).tandem$viewDistance();
    }
  }

  private static void bind(Session var0) {
    Minecraft var1 = client();
    MinecraftAccess var2 = (MinecraftAccess) var1;
    var2.tandem$user(var0.user);
    var2.tandem$gui(var0.gui);
    var2.tandem$keys(var0.keys);
    var1.level = var0.level;
    var1.player = var0.player;
    var1.gameMode = var0.gameMode;
    var0.render.bind(var1);
    var1.options.setServerRenderDistance(var0.viewDistance);
    if (var0.tags != null) {
      var0.tags.bind();
    }
  }

  public static void withListener(PacketListener var0, Runnable var1) {
    Connection var2 =
        var0 instanceof CommonListenerAccess var4
            ? var4.tandem$connection()
            : (var0 instanceof HandshakeAccess var3 ? var3.tandem$connection() : null);
    Session var5 = var2 == null ? null : forConnection(var2);
    if (var5 == null) {
      var1.run();
    } else {
      inSession(var5, var1);
    }
  }

  public static void inSession(Session var0, Runnable var1) {
    if (!var0.closed) {
      Session var2 = context == null ? foreground() : context;
      if (var2 == var0) {
        var1.run();
        capture(var0);
      } else {
        if (var2 != null) {
          capture(var2);
        }

        Session var3 = context;
        context = var0;
        try {
          bind(var0);
          try {
            var1.run();
          } finally {
            capture(var0);
          }
        } finally {
          context = var3;
          if (var2 != null) {
            bind(var2);
          }
        }
      }
    }
  }

  public static void trackCurrent() {
    Minecraft var0 = client();
    if (active == null
        && context == null
        && var0.player != null
        && var0.player.connection.getConnection().isConnected()) {
      menu = null;
      if (launcherUser == null) {
        launcherUser = var0.getUser();
        launcherKeys = var0.getProfileKeyPairManager();
      }

      if (baseRender == null) {
        baseRender = RenderContext.current(var0);
      }

      active =
          new Session(
              var0.getUser(),
              var0.gui,
              var0.getProfileKeyPairManager(),
              var0.getCurrentServer(),
              baseRender);
      active.connection = var0.player.connection.getConnection();
      capture(active);
      active.tags = RegistryTags.capture(var0.player.connection.registryAccess());
      SESSIONS.add(active);
      CONNECTIONS.put(active.connection, active);
      BotDeck.primary = active;
    }
  }

  public static User offline(String var0) {
    if (!var0.matches("[A-Za-z0-9_]{3,16}")) {
      throw new IllegalArgumentException("tandem.invalid_name");
    } else {
      UUID var1 =
          UUID.nameUUIDFromBytes(("OfflinePlayer:" + var0).getBytes(StandardCharsets.UTF_8));
      return new User(var0, var1, "botdeck:offline", Optional.empty(), Optional.empty());
    }
  }

  public static Session connect(User var0, ProfileKeyPairManager var1, ServerData var2) {
    return connect(var0, var1, var2, client().getSingleplayerServer() != null);
  }

  public static Session connect(
      User var0, ProfileKeyPairManager var1, ServerData var2, boolean local) {
    Minecraft var3 = client();
    trackCurrent();
    boolean background = "botdeck:offline".equals(var0.getAccessToken());
    if (local && (!background || active == null || !active.connection.isMemoryConnection())) {
      throw new IllegalStateException("tandem.multiplayer_only");
    } else if ((!background || local) && active != null && !active.ready()) {
      throw new IllegalStateException("tandem.wait_for_player");
    } else if (SESSIONS.size() >= Config.maxSessions) {
      throw new IllegalStateException("tandem.session_limit");
    } else if (SESSIONS.stream()
        .anyMatch(
            var2x ->
                !var2x.closed
                    && sameServer(var2x.server, var2)
                    && (var2x.user.getProfileId().equals(var0.getProfileId())
                        || var2x.user.getName().equalsIgnoreCase(var0.getName())))) {
      throw new IllegalStateException("tandem.already_connected");
    } else {
      if (launcherUser == null) {
        launcherUser = var3.getUser();
        launcherKeys = var3.getProfileKeyPairManager();
      }

      if (active != null) {
        capture(active);
        if (!background) release(active);
      }

      Gui var4 = new Gui(var3, new Hud(var3), ((GuiAccess) var3.gui).tandem$renderState());
      if (baseRender == null) {
        baseRender = RenderContext.current(var3);
      }

      Session var5 = new Session(var0, var4, var1, var2, RenderContext.create(var3));
      if (local) {
        Connection memory = Connection.connectToLocalServer(active.connection.getRemoteAddress());
        var5.connection = memory;
        CONNECTIONS.put(memory, var5);
        try {
          memory.initiateServerboundPlayConnection(
              active.connection.getRemoteAddress().toString(),
              0,
              new ClientHandshakePacketListenerImpl(
                  memory,
                  var3,
                  null,
                  null,
                  false,
                  null,
                  msg -> var5.status = msg.getString(),
                  new LevelLoadTracker(),
                  null));
          memory.send(new ServerboundHelloPacket(var0.getName(), var0.getProfileId()));
          SESSIONS.add(var5);
          return var5;
        } catch (RuntimeException error) {
          CONNECTIONS.remove(memory);
          memory.disconnect(Component.translatable("connect.aborted"));
          var5.render.close();
          throw error;
        }
      }
      SESSIONS.add(var5);
      if (!background) {
        active = var5;
        bind(var5);
        var3.setLevel(null);
        var3.gui.setScreen(new ConnectingScreen(var5));
        var3.prepareForMultiplayer();
      }
      Connection var6 = new Connection(PacketFlow.CLIENTBOUND);
      var5.dialing = true;
      var5.connection = var6;
      CONNECTIONS.put(var6, var5);
      if (!background) ((MinecraftAccess) var3).tandem$pending(var6);
      if (!background && SESSIONS.size() == 1) {
        var3.getDownloadedPackSource()
            .configureForServerControl(
                var6,
                switch (var2.getResourcePackStatus()) {
                  case ENABLED -> PackPromptStatus.ALLOWED;
                  case DISABLED -> PackPromptStatus.DECLINED;
                  case PROMPT -> PackPromptStatus.PENDING;
                  default -> throw new MatchException(null, null);
                });
      }

      Util.ioPool()
          .execute(
              () -> {
                try {
                  ServerAddress var5x = ServerAddress.parseString(var2.ip);
                  InetSocketAddress var6x =
                      ((ResolvedServerAddress)
                              ServerNameResolver.DEFAULT.resolveAddress(var5x).orElseThrow())
                          .asInetSocketAddress();
                  if (var5.closed) {
                    return;
                  }

                  Connection.connect(
                          var6x,
                          EventLoopGroupHolder.remote(var3.options.useNativeTransport()),
                          var6)
                      .syncUninterruptibly();
                  if (var5.closed) {
                    var6.disconnect(Component.translatable("connect.aborted"));
                    return;
                  }

                  var6.initiateServerboundPlayConnection(
                      var5x.getHost(),
                      var5x.getPort(),
                      LoginProtocols.SERVERBOUND,
                      LoginProtocols.CLIENTBOUND,
                      new ClientHandshakePacketListenerImpl(
                          var6,
                          var3,
                          var2,
                          new AccountScreen(null),
                          false,
                          null,
                          var1xx -> var5.status = var1xx.getString(),
                          new LevelLoadTracker(),
                          null),
                      false);
                  var6.send(new ServerboundHelloPacket(var0.getName(), var0.getProfileId()));
                  var5.dialing = false;
                } catch (Exception var7) {
                  scheduleDisconnect(
                      var5,
                      Component.translatable("botdeck.connecting")
                          .append(
                              " " + var7.getClass().getSimpleName() + ": " + var7.getMessage()));
                  LOG.warn(
                      "Tandem connection failed for {}: {}",
                      var0.getName(),
                      var7.getClass().getSimpleName());
                }
              });
      return var5;
    }
  }

  public static void scheduleDisconnect(Session var0, Component var1) {
    pendingDisconnects.add(
        () -> {
          if (!var0.closed) {
            var0.status = var1.getString();
            var0.unexpectedDisconnect = true;
            reportStatus(var1);
            disconnect(var0);
          }
        });
  }

  private static void release(Session var0) {
    if (var0.player != null) {
      var0.player.input = var0.idle;
      var access = (dev.botdeck.mixin.Actions) (Object) client();
      var0.clickDelay = access.botdeck$delay();
      var0.missTime = access.botdeck$miss() > 10 ? 0 : access.botdeck$miss();
      var0.player.setSprinting(false);
      if (var0.gameMode != null) {
        if (!var0.automation.owns(false) && var0.gameMode.isDestroying())
          var0.gameMode.stopDestroyBlock();
        if (!var0.automation.owns(true) && var0.player.isUsingItem())
          var0.gameMode.releaseUsingItem(var0.player);
      }
    }

    KeyMapping.releaseAll();
  }

  private static boolean sameServer(ServerData var0, ServerData var1) {
    if (var0 != null && var1 != null) {
      ServerAddress var2 = ServerAddress.parseString(var0.ip.trim());
      ServerAddress var3 = ServerAddress.parseString(var1.ip.trim());
      return var2.getPort() == var3.getPort() && var2.getHost().equalsIgnoreCase(var3.getHost());
    } else {
      return var0 == var1;
    }
  }

  public static boolean cycle() {
    Minecraft var0 = client();
    if (var0.isSameThread() && var0.gui.screen() == null && var0.player != null) {
      trackCurrent();
      int var1 = SESSIONS.indexOf(active);
      if (var1 < 0) {
        return false;
      } else {
        for (int var2 = 1; var2 < SESSIONS.size(); var2++) {
          Session var3 = SESSIONS.get((var1 + var2) % SESSIONS.size());
          if (var3.ready()) {
            select(var3);
            return true;
          }
        }

        return false;
      }
    } else {
      return false;
    }
  }

  // Switch to the bot from the browser without creating a fake network player.
  public static void visitFromMenu() {
    Minecraft mc = client();
    if (active != null
        || mc.player != null
        || !BotDeck.remoteRunning()
        || BotDeck.bot == null
        || !BotDeck.bot.ready()) return;
    Session shell = foreground();
    capture(shell);
    if (mc.gui.screen()
        instanceof net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen)
      mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
    select(BotDeck.bot);
  }

  public static void returnToMenu() {
    Minecraft mc = client();
    if (menu == null || active == null || active != BotDeck.bot || BotDeck.primary != null) return;
    capture(active);
    if (!active.closed) release(active);
    active = null;
    bind(menu);
    mc.gameRenderer.resetData();
    mc.setLevel(null);
    mc.hitResult = null;
    mc.crosshairPickEntity = null;
    mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
  }

  public static void select(Session var0) {
    Minecraft var1 = client();
    if (!var1.isSameThread()) {
      throw new IllegalStateException("Session selection must run on the client thread");
    } else if (var0 != active && var0.ready()) {
      if (active != null && !active.closed) {
        capture(active);
        release(active);
      }

      active = var0;
      bind(var0);
      var1.getSoundManager().stop();
      var1.particleEngine.setLevel(var0.level);
      var1.gameRenderer.resetData();
      var1.gameRenderer.setLevel(var0.level);
      var0.render.resize(var1);
      var1.setCameraEntity(var0.player);
      var access = (dev.botdeck.mixin.Actions) (Object) var1;
      access.botdeck$delay(var0.clickDelay);
      access.botdeck$miss(var0.missTime);
      var1.hitResult = var0.player.raycastHitResult(1f, var0.player);
      var1.crosshairPickEntity =
          var1.hitResult instanceof net.minecraft.world.phys.EntityHitResult h
              ? h.getEntity()
              : null;
      var0.player.input = new KeyboardInput(var1.options);
      ((MinecraftAccess) var1).tandem$pending(null);
      var1.gui.setScreen(null);
      var1.updateTitle();

      for (Consumer var3 : TandemApi.SWITCH_LISTENERS) {
        try {
          var3.accept(var0.id);
        } catch (RuntimeException var5) {
          LOG.warn("Tandem switch listener failed", var5);
        }
      }
    }
  }

  public static void tick() {
    if (initialized && !closing && !inBackground()) {
      initializeClient();

      Runnable var0;
      while ((var0 = pendingDisconnects.poll()) != null) {
        var0.run();
      }

      Minecraft var1 = client();
      trackCurrent();
      if (active != null) {
        capture(active);
      }

      for (Session var3 : List.copyOf(SESSIONS)) {
        if (var3 != active
            && !var3.closed
            && !var3.dialing
            && (!var1.isPaused() || !var3.connection.isMemoryConnection())) {
          try {
            inSession(
                var3,
                () -> {
                  if (var3.gameMode != null && var3.player != null && var3.level != null) {
                    if (var3.level.hasChunkAt(var3.player.blockPosition())) {
                      Runnable var1x = var3.player.connection.getPlayerCompiledSectionCallback();
                      if (var1x != null) {
                        var1x.run();
                      }
                    }

                    var3.gameMode.tick();
                    var3.player.input = var3.idle;
                    var3.idle.keyPresses = net.minecraft.world.entity.player.Input.EMPTY;
                    if (var3 == BotDeck.bot||var3==BotDeck.primary) var3.automation.tick(var3);
                    if (var3.clickDelay > 0) var3.clickDelay--;
                    if (var3.missTime > 0) var3.missTime--;
                    var3.level.tickRateManager().tick();
                    var3.level.update();
                    var3.level.tickEntities();
                    var3.level.tickBlockEntities();
                    var3.level.tick(() -> true);
                    var3.player.sendChanges();
                    var3.player.connection.send(ServerboundClientTickEndPacket.INSTANCE);
                    var3.gui.hud.tick(false);
                    var3.gui.chatListener().tick();
                  } else if (var3.connection != null) {
                    var3.connection.tick();
                  }
                });
          } catch (RuntimeException error) {
            LOG.error("Background tick failed for {}", var3, error);
            scheduleDisconnect(
                var3,
                Component.translatable("botdeck.error").append(error.getClass().getSimpleName()));
            continue;
          }
          if (var3.connection != null && !var3.connection.isConnected()) {
            scheduleDisconnect(
                var3,
                (Component)
                    (var3.connection.getDisconnectionDetails() == null
                        ? Component.translatable("botdeck.closed")
                        : var3.connection.getDisconnectionDetails().reason()));
          }
        }
      }

      if (active != null && active.ready() && var1.gui.screen() instanceof ConnectingScreen) {
        var1.gui.setScreen(null);
      }

      BotDeck.tick();
    }
  }

  public static void disconnect(Session var0) {
    if (!var0.closed) {
      if (var0 == BotDeck.bot||var0==BotDeck.primary) inSession(var0, () -> var0.automation.release(var0));
      var0.closed = true;
      if (var0.connection != null) {
        CONNECTIONS.remove(var0.connection);
        var0.connection.disconnect(Component.translatable("disconnect.quitting"));
      }

      SESSIONS.remove(var0);
      if (var0 == BotDeck.primary
          && active == BotDeck.bot
          && active != null
          && !var0.connection.isMemoryConnection()) {
        menu = new Session(var0.user, var0.gui, var0.keys, null, var0.render);
        menu.viewDistance = 0;
      }
      if (var0 == active && var0 == BotDeck.bot && BotDeck.primary == null && menu != null)
        returnToMenu();
      if (var0 == active) {
        Session var1 = SESSIONS.stream().filter(Session::ready).findFirst().orElse(null);
        if (var1 != null) {
          select(var1);
        } else {
          active = null;
          mcRestoreUser();
          if (baseRender != null) {
            baseRender.bind(client());
          }

          client().disconnectWithProgressScreen();
          client().gui.setScreen(new AccountScreen(null));
        }
      }

      var0.render.close();
      if (var0 == BotDeck.bot) BotDeck.closed(var0);
      if (var0 == BotDeck.primary) {BotDeck.mainClosed();BotDeck.primary = null;}
    }
  }

  private static void mcRestoreUser() {
    if (launcherUser != null) {
      ((MinecraftAccess) client()).tandem$user(launcherUser);
      ((MinecraftAccess) client()).tandem$keys(launcherKeys);
    }
  }

  // Vanilla owns the foreground teardown. Never disconnect the independent
  // remote bot or select its world as a side effect of leaving the main server.
  public static void leaveWorld() {
    if (closing) return;
    if (!BotDeck.remoteRunning() || (active != null && active == BotDeck.bot)) {
      closeAll();
      return;
    }
    Session leaving = active; BotDeck.mainClosed();
    active = null;
    BotDeck.primary = null;
    if (leaving != null) {
      leaving.closed = true;
      CONNECTIONS.remove(leaving.connection);
      SESSIONS.remove(leaving);
      if (leaving.connection.isConnected())
        leaving.connection.disconnect(Component.translatable("disconnect.quitting"));
    }
    menu = null;
  }

  public static void closeAll() {
    if (!closing) {
      closing = true;

      try {
        BotDeck.shutdown();
        if (baseRender != null) {
          baseRender.bind(client());
        }

        for (Session var1 : SESSIONS) {
          var1.closed = true;
          if (var1.connection != null) {
            var1.connection.disconnect(Component.translatable("disconnect.quitting"));
          }

          var1.render.close();
        }

        SESSIONS.clear();
        pendingDisconnects.clear();
        baseRender = null;
        menu = null;
        CONNECTIONS.clear();
        active = null;
        context = null;
        mcRestoreUser();
      } finally {
        closing = false;
      }
    }
  }

  public static void reloadRenderContexts() {
    if (clientInitialized) {
      for (Session var1 : SESSIONS) {
        var1.render.extractor.onResourceManagerReload(client().getResourceManager());
        var1.render.extractor.allChanged();
      }
    }
  }
}
