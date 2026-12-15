package dev.botdeck;

import dev.exocutor.tandem.Session;
import dev.exocutor.tandem.Tandem;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class BotDeck implements ClientModInitializer {
  public static Settings settings = new Settings();
  public static Settings mainSettings = new Settings();
  static boolean editMain;

  public static boolean backgroundClicks() {
    return running(primary, mainSettings) || running(bot, settings);
  }

  private static boolean running(Session session, Settings profile) {
    return profile.clicking
        && (profile.left.enabled || profile.right.enabled)
        && session != null
        && !session.closed
        && session.ready();
  }

  static Settings selected() {
    return editMain ? mainSettings : settings;
  }

  static Settings profile(Session s) {
    return s == primary ? mainSettings : settings;
  }

  static Remote control(Session s) {
    return s == primary ? Remote.main : Remote.alt;
  }

  static Session healthExit;
  public static String status = "";
  public static Session primary;
  public static Session bot;
  private static Path config;
  private static boolean initialized;
  static KeyMapping panel, swap, click, halt;
  private static boolean stopForHealth;
  private static long nextRetry;
  private static long connectedSince;
  private static int retries;
  private static boolean retryAllowed, retryPending;

  // Captured only on explicit connect. Never resolve retries against the new foreground world.
  private record Target(User user, ServerData server, boolean local) {}

  private static Target target;

  public static boolean remoteRunning() {
    return target != null && !target.local() && (live() || retryPending);
  }

  static boolean pending() {
    return retryPending;
  }

  private static final Map<Connection, Boolean> plainConnections =
      Collections.synchronizedMap(new WeakHashMap<>());

  public void onInitializeClient() {
    Tandem.init();
    var category =
        KeyMapping.Category.register(Identifier.fromNamespaceAndPath("botdeck", "controls"));
    panel = key("panel", 65, category);
    swap = key("swap", 66, category);
    click = key("click", 67, category);
    halt = key("halt", 69, category);
    net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register(
        (mc, screen, w, h) -> {
          if (screen instanceof net.minecraft.client.gui.screens.TitleScreen
              || screen
                  instanceof net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
              || screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen) {
            net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.allowKeyPress(screen)
                .register(
                    (current, event) -> {
                      if (mc.player != null
                          || !remoteRunning()
                          || mc.gui.overlay() != null
                          || current.getFocused()
                              instanceof net.minecraft.client.gui.components.EditBox) return true;
                      if (swap.matches(event)) {
                        Tandem.visitFromMenu();
                        return false;
                      }
                      if (panel.matches(event)) {
                        mc.gui.setScreen(new Panel(current));
                        return false;
                      }
                      if (halt.matches(event)) {
                        halt();
                        return false;
                      }
                      if (click.matches(event)) {
                        selected().clicking = !selected().clicking;
                        return false;
                      }
                      return true;
                    });
          }
        });
    HudElementRegistry.addLast(
        Identifier.fromNamespaceAndPath("botdeck", "status"), (g, t) -> Panel.hud(g));
  }

  private static KeyMapping key(String action, int code, KeyMapping.Category category) {
    return KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key.botdeck." + action, code, category));
  }

  public static String tr(String key) {
    return Component.translatable("botdeck." + key).getString();
  }

  private static boolean pressed(KeyMapping k) {
    boolean seen = false;
    while (k.consumeClick()) seen = true;
    return seen;
  }

  public static boolean plain(Connection var0) {
    if (plainConnections.containsKey(var0)) {
      return true;
    } else {
      Session var1 = Tandem.forConnection(var0);
      if (var1 != null && "botdeck:offline".equals(var1.user.getAccessToken())) {
        plainConnections.put(var0, true);
        return true;
      } else {
        return false;
      }
    }
  }

  public static void tick() {
    Minecraft var0 = Tandem.client();

    if (!initialized) {
      config = var0.gameDirectory.toPath().resolve("config/botdeck-single.properties");

      try {
        var props = Settings.read(config);
        ThemeManager.load(props);
        settings = Settings.from(props);
        editMain = Boolean.parseBoolean(props.getProperty("editMain", "false"));
        var mainProps = new java.util.Properties();
        props.forEach(
            (k, v) -> {
              if (k.toString().startsWith("main.")) mainProps.put(k.toString().substring(5), v);
            });
        mainProps.putIfAbsent("voice", "false");
        mainSettings = Settings.from(mainProps);
      } catch (Exception var4) {
        mainSettings.voice = false;
        Tandem.LOG.warn("BotDeck settings", var4);
      }

      initialized = true;
    }

    Component var1 = Tandem.takeStatus();
    if (!var1.getString().isBlank()) {
      status = var1.getString();
    }

    if (healthExit != null) {
      var session = healthExit;
      healthExit = null;
      if (session == primary && !session.closed) {
        mainSettings.clicking = false;
        session.connection.disconnect(Component.literal(tr("healthStop")));
      }
    }
    if (stopForHealth) {
      stopForHealth = false;
      stop();
      settings.clicking = false;
      status = tr("healthStop");
    }

    if (primary != null && primary.closed) primary = null;

    if (bot != null && !bot.closed) {
      if (bot.ready()) {
        if (connectedSince == 0L) {
          connectedSince = System.currentTimeMillis();
        }

        if (System.currentTimeMillis() - connectedSince >= 60000L) {
          retries = 0;
        }
      } else {
        connectedSince = 0L;
      }
    }

    if (retryPending) {
      if (retryAllowed
          && (settings.clicking)
          && settings.reconnect
          && target != null
          && (!target.local() || primary != null && primary.ready())
          && retries < 3) {
        if (nextRetry == 0) nextRetry = System.currentTimeMillis() + (15000L << retries);
        if (System.currentTimeMillis() >= nextRetry) {
          retries++;
          nextRetry = 0;
          connect(false);
        }
      } else {
        nextRetry = 0;
        retryPending = false;
      }
    }

    boolean open = pressed(panel),
        change = pressed(swap),
        toggle = pressed(click),
        stop = pressed(halt);
    if (!var0.isWindowActive()
        || var0.gui.screen() != null
        || var0.gui.overlay() != null
        || var0.player == null) return;
    if (stop) halt();
    else if (toggle) selected().clicking = !selected().clicking;
    if (change) switchPlayer();
    if (open) var0.gui.setScreen(new Panel());
  }

  public static void closed(Session s) {
    if (s != bot) return;
    Remote.alt.close();
    if (!s.status.isBlank()) status = s.status;
    retryPending = s.unexpectedDisconnect && retryAllowed;
    connectedSince = 0;
    bot = null;
  }

  static void healthStop() {
    stopForHealth = true;
  }

  public static boolean owns(boolean use) {
    var current = Tandem.active();
    return current != null
        && !current.closed
        && Tandem.client().player == current.player
        && current.automation.owns(use);
  }

  public static void mainClosed() {
    mainSettings.clicking = false;
    Remote.main.close();
    healthExit = null;
  }

  public static void halt() {
    Remote.alt.reset();
    Remote.main.reset();
    settings.clicking = mainSettings.clicking = false;
    if (primary != null && !primary.closed) {
      var s = primary;
      s.automation.resetNotice();
      Tandem.inSession(s, () -> s.automation.release(s));
    }
    nextRetry = 0;
    retryPending = false;
    if (bot != null && !bot.closed) {
      bot.automation.resetNotice();
      Tandem.inSession(bot, () -> bot.automation.release(bot));
    }
    status = tr("halted");
  }

  public static void shutdown() {
    mainClosed();
    Remote.alt.close();
    halt();
    status = "";
    target = null;
    bot = primary = null;
    retryPending = retryAllowed = stopForHealth = false;
  }

  public static void save() {
    if (config != null) {
      try {
        var props = settings.properties();
        ThemeManager.write(props);
        mainSettings.properties().forEach((k, v) -> props.put("main." + k, v));
        props.setProperty("editMain", "" + editMain);
        Settings.write(config, props);
      } catch (Exception var1) {
        status = tr("saveError") + var1.getMessage();
      }
    }
  }

  public static void start() {
    connect(true);
  }

  private static void connect(boolean var0) {
    Minecraft var1 = Tandem.client();

    try {
      if (bot != null && !bot.closed) {
        if (bot.ready()) {
          Tandem.select(bot);
        } else {
          status = tr("connecting");
        }

        return;
      }

      if (!var0) {
        if (target != null) connectTarget(target);
        return;
      }
      Tandem.trackCurrent();
      if (primary == null || primary.closed) {
        primary = Tandem.active();
      }

      if (primary == null
          || !primary.ready()
          || (primary.server == null && var1.getSingleplayerServer() == null)) {
        status = tr("first");
        return;
      }

      if (settings.name.equalsIgnoreCase(primary.user.getName())) {
        status = tr("nameError");
        return;
      }

      if (!settings.name.matches("[A-Za-z0-9_]{3,16}")) {
        status = tr("nameError");
        return;
      }
      Remote.alt.owner = primary.player.getUUID();
      User var2 = Tandem.offline(settings.name);
      ServerData var3 =
          primary.server == null
              ? new ServerData("Local", "localhost", ServerData.Type.LAN)
              : new ServerData(primary.server.name, primary.server.ip, primary.server.type());
      if (primary.server != null)
        var3.setResourcePackStatus(primary.server.getResourcePackStatus());
      if (var0) save();
      if (var0) {
        retries = 0;
        nextRetry = 0L;
      }

      connectTarget(new Target(var2, var3, primary.connection.isMemoryConnection()));
    } catch (Exception var4) {
      status = tr("error") + var4.getMessage();
      Tandem.LOG.warn("BotDeck connect failed", var4);
    }
  }

  private static void connectTarget(Target destination) {
    bot =
        Tandem.connect(
            destination.user(),
            ProfileKeyPairManager.EMPTY_KEY_MANAGER,
            destination.server(),
            destination.local());
    target = destination;
    retryAllowed = true;
    retryPending = false;
    status =
        tr("connecting") + " " + destination.user().getName() + tr("to") + destination.server().ip;
  }

  public static void switchPlayer() {
    if (primary == null && remoteRunning()) {
      if (Tandem.active() == null) Tandem.visitFromMenu();
      else if (Tandem.active() == bot) Tandem.returnToMenu();
      return;
    }
    Session var0 = Tandem.active() == bot ? primary : bot;
    if (var0 != null && !var0.closed && var0.ready()) {
      Tandem.select(var0);
    } else {
      status = tr("waiting");
    }
  }

  public static void stop() {
    settings.clicking = false;
    Remote.alt.close();
    target = null;
    retryPending = retryAllowed = false;
    nextRetry = 0L;
    if (bot != null && !bot.closed) {
      Tandem.disconnect(bot);
    }

    bot = null;
    status = tr("offline");
  }

  static boolean live() {
    return bot != null && !bot.closed;
  }

  static String liveStatus() {
    if (nextRetry > 0)
      return tr("retry")
          + " "
          + Math.max(0, (nextRetry - System.currentTimeMillis() + 999) / 1000)
          + " "
          + tr("sec");
    if (!live()) return status.isBlank() ? tr("offline") : status;
    if (!bot.ready()) return tr("connecting") + " " + bot.status;
    if (!bot.automation.reason.isEmpty()) return tr(bot.automation.reason);
    return tr(Tandem.active() == bot ? "foreground" : "background");
  }
}
