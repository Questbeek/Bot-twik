package dev.botdeck;

import static dev.botdeck.BotDeck.*;
import static dev.botdeck.RoundedRenderer.*;
import static dev.botdeck.ThemeManager.*;

import dev.exocutor.tandem.Session;
import dev.exocutor.tandem.Tandem;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;

public final class Panel extends Screen {
  final Screen parent;
  final UiSurface surface = new UiSurface("deck");
  final AnimationManager anim = new AnimationManager();
  final RoundedRenderer d = new RoundedRenderer();
  final NavigationPanel nav = new NavigationPanel();
  final ThemeEditor editor = new ThemeEditor();
  final ScrollPanel scroll = new ScrollPanel();
  Settings s = selected();
  int tab = s.page, total, rev, px, py;
  int a = 300, c = 764, top = 164, row = 55, rows = 6;
  float zoom, x0, y0;
  boolean closing, expanded, dirty = true, connected, refresh;
  String draft = settings.name,
      trust = "",
      query = "",
      note = "",
      tip = "",
      hover = "",
      pressedId = "",
      preset = "";
  long noteUntil, hoverSince, lastDraw, now, pressUntil;
  final ArrayList<Hit> hits = new ArrayList<>();
  TextField field;
  Slider drag;
  Dropdown drop;
  int pressX;

  record Hit(int x, int y, int w, int h, String help, Runnable run) {
    boolean contains(int u, int v) {
      return u >= x && u < x + w && v >= y && v < y + h;
    }
  }

  public Panel() {
    this(null);
  }

  public Panel(Screen p) {
    super(Component.literal("BotDeck"));
    parent = p;
  }

  public boolean isPauseScreen() {
    return false;
  }

  protected void init() {
    dirty = true;
  }

  private void focusText(TextField next) {
    if (field == next) return;
    field = next;
    minecraft.onTextInputFocusChange(this, next != null);
  }

  public boolean isInputCaptured() {
    return field != null;
  }

  public boolean capturesInput() {
    return field != null;
  }

  public void removed() {
    focusText(null);
    save();
    surface.close();
  }

  public void onClose() {
    closing = true;
    dirty = true;
  }

  public void tick() {
    if (closing && anim.values.getOrDefault("open", 0d) < .01) minecraft.gui.setScreen(parent);
  }

  Session subject() {
    return editMain ? primary : bot;
  }

  Remote control() {
    return editMain ? Remote.main : Remote.alt;
  }

  String playerName() {
    return subject() != null
        ? subject().user.getName()
        : editMain ? minecraft.getUser().getName() : settings.name;
  }

  boolean valid(String n) {
    return n.matches("[A-Za-z0-9_]{3,16}");
  }

  void selectProfile(boolean main) {
    if (main == editMain) return;
    editMain = main;
    s = selected();
    query = trust = "";
    draft = settings.name;
    expanded = false;
    go(tab);
  }

  void go(int i) {
    s.page = tab = i;
    focusText(null);
    drop = null;
    drag = null;
    noteUntil = 0;
    anim.values.remove("tab");
    dirty = true;
  }

  void toast(String k) {
    note = tr(k);
    noteUntil = System.nanoTime() + 2400000000L;
    dirty = true;
  }

  static String[] tabs = {"home", "main", "click", "remote", "audio", "damage", "prefs", "design"};
  static String[] glyph = {"users", "user", "mouse", "chat", "mic", "heart", "gear", "brush"};
  static String[] hints = {"p0", "", "p2", "p3", "p4", "p5", "p6", "p7"};

  boolean hot(int x, int y, int w, int h) {
    return drop == null && px >= x && py >= y && px < x + w && py < y + h;
  }

  Hit hit(int x, int y, int w, int h, String hint, Runnable fn) {
    Hit v = new Hit(x, y, w, h, hint, fn);
    hits.add(v);
    return v;
  }

  double heat(int x, int y, int w, int h) {
    String k = x + "." + y;
    boolean over = hot(x, y, w, h);
    return anim.to(k, over ? 1 : 0, 0);
  }

  class Button {
    void draw(
        int x,
        int y,
        int w,
        int h,
        String icon,
        String label,
        boolean on,
        String help,
        Runnable run) {
      double v = heat(x, y, w, h);
      int color = on ? WHITE : mix(0xd9d6df, WHITE, v);
      hit(x, y, w, h, help, run);
      if (on) d.lightBox(x, y, w, h, 13, (int) (60 + 35 * v));
      else
        d.panel(
            x,
            y,
            w,
            h,
            13,
            mix(d.tile, d.accent, .19 * v),
            d.base,
            mix(d.edge, d.light, v),
            (int) (45 * v));
      int n = icon.isEmpty() ? 0 : Math.min(25, h - 12), size = h > 55 ? 23 : h >= 44 ? 18 : 16;
      int off = pressedId.equals(x + "." + y) && now < pressUntil ? 2 : 0;
      int len = FontRenderer.width(d.g, label, 2, size), pad = label.isEmpty() ? 0 : 9;
      if (n > 0)
        d.icon(icon, x + Math.max(6, (w - n - pad - len) / 2), y + (h - n) / 2 + off, n, color);
      if (!label.isEmpty())
        d.center(label, x + n + pad, y + h / 2 + off, w - n - pad - 4, 2, size, color);
    }
  }

  final Button button = new Button();

  class Toggle {
    void draw(int x, int cy, boolean set, String id) {
      double v = anim.to("t" + id, set ? 1 : 0);
      int col = mix(0x403f49, d.accent, v);
      var sh = new RoundRectangle2D.Float(x, cy - 13, 51, 26, 26, 26);
      d.g.setColor(new Color(col));
      d.g.fill(sh);
      d.stroke(sh, mix(0x616069, d.light, v), 1, (int) (60 * v));
      d.g.setColor(new Color(mix(0xc2bfc9, WHITE, v)));
      d.g.fillOval(x + 3 + (int) (25 * v), cy - 10, 20, 20);
    }
  }

  final Toggle toggleControl = new Toggle();

  class Slider {
    final int x, w, lo, hi;
    final IntConsumer set;

    Slider(int x, int w, int lo, int hi, IntConsumer set) {
      this.x = x;
      this.w = w;
      this.lo = lo;
      this.hi = hi;
      this.set = set;
    }

    void update(int cursor) {
      set.accept(lo + (int) Math.round(Math.clamp((cursor - x) / (double) w, 0, 1) * (hi - lo)));
      dirty = true;
    }

    void draw(int y, int value, String k) {
      double v = anim.to("sl" + k, (value - lo) / (double) (hi - lo));
      int end = x + (int) (v * w);
      d.line(x, y, x + w, y, 0x403b46, 9);
      d.g.setPaint(
          new java.awt.GradientPaint(x, y, new Color(d.accent), x + w, y, new Color(d.light)));
      d.g.fillRoundRect(x, y - 4, Math.max(1, end - x), 8, 8, 8);
      d.dot(end, y, 10, d.accent);
      d.dot(end, y, 8, WHITE);
      hit(
          x - 9,
          y - 15,
          w + 18,
          30,
          lo + " – " + hi,
          () -> {
            drag = this;
            update(pressX);
          });
    }
  }

  class TextField {
    String id, value;
    int max;
    Consumer<String> change;
    boolean all = true;

    TextField(String id, String value, int max, Consumer<String> change) {
      this.id = id;
      this.value = value;
      this.max = max;
      this.change = change;
    }

    void edit(String add, boolean erase) {
      String n = all ? "" : value;
      if (erase && !n.isEmpty()) n = n.substring(0, n.offsetByCodePoints(n.length(), -1));
      n += add.replaceAll("[\\p{Cntrl}]", "");
      if (n.length() > max) n = n.substring(0, max);
      if (id.startsWith("rate") && !n.matches("[0-9]*")) return;
      all = false;
      value = n;
      change.accept(n);
      dirty = true;
    }
  }

  void boxInput(
      int x,
      int y,
      int w,
      int h,
      String id,
      String value,
      String placeholder,
      int max,
      boolean enabled,
      Consumer<String> set) {
    boolean focused = field != null && field.id.equals(id);
    String v = focused ? field.value : value;
    boolean bad =
        focused
            && (id.startsWith("rate") && !v.equals(value)
                || id.equals("name") && !valid(v)
                || id.equals("hex") && !v.matches("#?[0-9a-fA-F]{6}"));
    d.panel(
        x,
        y,
        w,
        h,
        10,
        d.base,
        mix(d.base, d.accent, .05),
        bad ? RED : focused ? d.light : d.edge,
        focused ? 45 : 0);
    if (focused && field.all) {
      d.g.setColor(rgba(d.accent, 85));
      d.g.fillRoundRect(x + 6, y + 5, w - 12, h - 10, 6, 6);
    }
    boolean number = id.startsWith("rate") || id.equals("hex");
    if (v.isEmpty() && !focused) d.text(placeholder, x + 13, y + h / 2, w - 24, 0, 16, MUTED);
    else {
      String show = v + (focused && !field.all ? "|" : "");
      int face = number ? 6 : 1, size = number ? 20 : 17;
      while (focused && show.length() > 1 && FontRenderer.width(d.g, show, face, size) > w - 16)
        show = show.substring(1);
      d.center(
          show,
          x + 5,
          y + h / 2,
          w - 10,
          face,
          size,
          bad ? RED : !enabled ? MUTED : number ? d.light : WHITE);
    }
    if (enabled) hit(x, y, w, h, placeholder, () -> focusText(new TextField(id, value, max, set)));
  }

  class Dropdown {
    int x, y, w;
    String[] labels;
    IntConsumer change;

    Dropdown(int x, int y, int w, String[] labels, IntConsumer fn) {
      this.x = x;
      this.y = y;
      this.w = w;
      this.labels = labels;
      change = fn;
    }

    void draw() {
      int h = labels.length * 40 + 8;
      int b = y + 44 + h > 596 ? y - h - 4 : y + 44;
      int n = (int) (h * anim.to("dropdown", 1, 0));
      var clip = d.g.getClip();
      d.g.clipRect(x - 8, b - 6, w + 16, n + 7);
      d.panel(x, b, w, h, 13, d.tile, d.base, d.light, 55);
      for (int i = 0; i < labels.length; i++) {
        int yy = b + 4 + 40 * i;
        if (px >= x && px < x + w && py >= yy && py < yy + 40)
          d.lightBox(x + 4, yy, w - 8, 39, 9, 20);
        d.center(labels[i], x + 2, yy + 20, w - 4, 2, 16, WHITE);
      }
      d.g.setClip(clip);
    }

    void choose(int u, int v) {
      int h = labels.length * 40 + 8, b = y + 44 + h > 596 ? y - h - 4 : y + 44;
      if (u >= x && u < x + w && v >= b + 4 && v < b + h - 4) change.accept((v - b - 4) / 40);
    }
  }

  void dropdown(int x, int y, int w, String[] options, int index, IntConsumer fn) {
    d.card(x, y, w, 40);
    d.text(options[index], x + 13, y + 20, w - 38, 2, 16, WHITE);
    d.icon("down", x + w - 27, y + 11, 18, d.light);
    hit(
        x,
        y,
        w,
        40,
        tr("mode"),
        () -> {
          drop = new Dropdown(x, y, w, options, fn);
          anim.values.remove("dropdown");
        });
  }

  class Tooltip {
    void draw() {
      Hit h = find(px, py);
      String t = h == null ? "" : h.help;
      if (!Objects.equals(t, hover)) {
        hover = t;
        hoverSince = now;
      }
      if (tab == 7 && Arrays.asList(names).contains(t)) return;
      if (now < noteUntil) t = note;
      else if (t.isBlank() || now - hoverSince < 580000000L || drag != null || drop != null) return;
      int w = Math.min(780, FontRenderer.width(d.g, t, 1, 15) + 32),
          x = Math.clamp(px + 12, 20, 1098 - w),
          y = Math.clamp(py + 20, 24, 550);
      d.panel(x, y, w, 38, 10, d.base, d.base, d.light, 18);
      d.center(t, x + 5, y + 19, w - 10, 1, 15, WHITE);
    }
  }

  final Tooltip tooltip = new Tooltip();

  Hit find(int x, int y) {
    for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).contains(x, y)) return hits.get(i);
    return null;
  }

  int ux(double x) {
    return (int) ((x - x0) / zoom);
  }

  int uy(double y) {
    return (int) ((y - y0) / zoom);
  }

  public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
    if (closing
        || e.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT
        || zoom <= 0) return false;
    int u = pressX = ux(e.x()), v = uy(e.y());
    dirty = true;
    focusText(null);
    if (drop != null) {
      var old = drop;
      drop = null;
      old.choose(u, v);
      return true;
    }
    Hit h = find(u, v);
    if (h != null) {
      pressedId = h.x + "." + h.y;
      pressUntil = System.nanoTime() + 115000000L;
      h.run.run();
    }
    return true;
  }

  public boolean mouseReleased(MouseButtonEvent e) {
    drag = null;
    scroll.tracking = false;
    dirty = true;
    return true;
  }

  public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
    if (drag != null) drag.update(ux(e.x()));
    else if (scroll.tracking) scroll.move(uy(e.y()));
    return true;
  }

  public boolean mouseScrolled(double mx, double my, double dx, double dy) {
    if (drop != null || dy == 0) return false;
    scroll.by(dy > 0 ? -1 : 1);
    return true;
  }

  public boolean keyPressed(KeyEvent e) {
    int k = e.key();
    dirty = true;
    if (e.isEscape()) {
      if (drop != null) drop = null;
      else if (field != null) focusText(null);
      else onClose();
      return true;
    }
    if (field != null) {

      if (k == 42 || k == 76) field.edit("", true);
      else if (e.isSelectAll()) field.all = true;
      else if (e.isPaste()) field.edit(minecraft.keyboardHandler.getClipboard(), false);
      else if (e.isCopy()) minecraft.keyboardHandler.setClipboard(field.value);
      else if (e.isConfirmation() || e.isCycleFocus()) focusText(null);
      return true;
    }
    if (BotDeck.halt.matches(e)) {
      BotDeck.halt();
      toast("halted");
      return true;
    }
    if (BotDeck.panel.matches(e)) {
      onClose();
      return true;
    }
    if (e.isDown() || e.isUp()) {
      scroll.by(e.isDown() ? 1 : -1);
      return true;
    }
    return false;
  }

  public boolean charTyped(CharacterEvent e) {
    if (field == null) return false;
    field.edit(e.codepointAsString(), false);
    return true;
  }

  class ScrollPanel {
    boolean tracking;
    int range, span, offset;

    void move(int y) {
      s.scroll[tab] =
          Math.clamp((int) Math.round((y - top - offset) * (double) range / span), 0, range);
      dirty = true;
    }

    void by(int n) {
      if (total <= rows) return;
      focusText(null);
      drag = null;
      s.scroll[tab] = Math.clamp(s.scroll[tab] + n, 0, total - rows);
      dirty = true;
    }

    int y(int i) {
      int j = i - s.scroll[tab];
      return j < 0 || j >= rows ? -1 : top + j * row;
    }

    void finish() {
      int max = Math.max(0, total - rows);
      if (s.scroll[tab] > max) {
        s.scroll[tab] = max;
        dirty = true;
      }
      if (max == 0) return;
      int x = a + c + 10, h = rows * row - 8, t = Math.max(24, h * rows / total);
      d.line(x, top + 3, x, top + h, d.edge, 4);
      int pos = top + (h - t) * s.scroll[tab] / max;
      d.line(x, pos + 3, x, pos + t, d.light, 5);
      hit(
          x - 7,
          top,
          15,
          h,
          "",
          () -> {
            tracking = true;
            range = max;
            span = h - t;
            offset = py < pos || py > pos + t ? t / 2 : py - pos;
            move(py);
          });
    }
  }

  class Cell {
    Hit h;

    Cell(Hit h) {
      this.h = h;
    }

    void help(String msg) {
      if (h != null) hits.set(hits.indexOf(h), new Hit(h.x, h.y, h.w, h.h, msg, h.run));
    }
  }

  Cell cell(int i, int x, int w, Supplier<String> val, int k, BooleanSupplier check, Runnable fn) {
    int y = scroll.y(i);
    if (y < 0) return new Cell(null);
    int h = row - 8;
    String t = val.get();
    Hit z = null;
    if (k == 1) {
      boolean on = check.getAsBoolean();
      double v = heat(x, y, w, h);
      d.panel(x, y, w, h, 12, mix(d.tile, d.accent, .1 * v), d.base, mix(d.edge, d.light, v), 0);
      d.text(t, x + 18, y + h / 2, w - 102, 2, 17, WHITE);
      toggleControl.draw(x + w - 70, y + h / 2, on, tab + "." + i);
      z = hit(x, y, w, h, t, fn);
    } else if (k == 4 || k == 5 || k == 8 || k == 7 || k == 6 && !t.startsWith("/msg ")) {
      d.icon(
          k == 4 ? "info" : k == 7 ? "heart" : k == 5 ? "bars" : "right",
          x + 8,
          y + 11,
          24,
          d.light);
      d.text(t, x + 43, y + h / 2, w - 48, k == 4 ? 2 : 1, 16, k == 4 ? d.light : MUTED);
      z = hit(x, y, w, h, t, () -> {});
    } else {
      button.draw(
          x, y, w, h, k == 3 ? "close" : k == 2 ? "play" : k >= 20 ? "mic" : "", t, k == 2, t, fn);
      z = hits.getLast();
    }
    return new Cell(z);
  }

  void input(int i, int x, int w, String key, String val, int len, Consumer<String> change) {
    int y = scroll.y(i);
    if (y >= 0)
      boxInput(x, y, w, row - 8, key, val, tr(key), len, !key.equals("name") || !connected, change);
  }

  void slider(String key, int value, int lo, int hi, IntConsumer fn) {
    int y = scroll.y(total++);
    if (y < 0) return;
    d.card(a, y, c, row - 8);
    d.text(tr(key), a + 16, y + 23, 255, 2, 16, WHITE);
    new Slider(a + 282, c - 395, lo, hi, fn).draw(y + 23, value, key);
    d.center("" + value, a + c - 91, y + 23, 85, 6, 18, d.light);
  }

  void action(String key, int k, Runnable r) {
    cell(total++, a, c, () -> tr(key), k, null, r);
  }

  void info(Supplier<String> label, int k) {
    cell(total++, a, c, label, k, null, () -> {});
  }

  void toggle(String key, BooleanSupplier check, Runnable r) {
    cell(total++, a, c, () -> tr(key), 1, check, r);
  }

  void pair(String key, int style, Runnable one, String other, int style2, Runnable two) {
    int half = (c - 5) / 2;
    cell(total, a, half, () -> tr(key), style, null, one);
    cell(total++, a + half + 5, c - half - 5, () -> tr(other), style2, null, two);
  }

  void remotePage() {
    toggle(
        "pm",
        () -> s.remote,
        () -> {
          s.remote = !s.remote;
          if (!s.remote) control().reset();
        });
    if (editMain) info(() -> tr("mainRemote"), 5);
    else
      info(
          () ->
              tr("owner")
                  + "    "
                  + (primary == null ? minecraft.getUser().getName() : primary.user.getName()),
          5);
    info(() -> tr("trusted") + "   /   " + s.trusted.size(), 4);
    input(total, a, c - 181, "who", trust, 16, v -> trust = v);
    cell(
        total++,
        a + c - 172,
        172,
        () -> tr("add"),
        2,
        null,
        () -> {
          var info = ready() ? subject().player.connection.getPlayerInfoIgnoreCase(trust) : null;
          if (info == null
              || info.getProfile().id().equals(control().owner)
              || info.getProfile().id().equals(subject().player.getUUID())) {
            toast("missing");
            return;
          }
          s.trusted.put(info.getProfile().id(), info.getProfile().name());
          trust = "";
          dirty = true;
        });
    s.trusted.forEach(
        (id, n) ->
            cell(
                    total++,
                    a,
                    c,
                    () -> "−   " + n,
                    3,
                    null,
                    () -> {
                      s.trusted.remove(id);
                      dirty = true;
                    })
                .help(id.toString()));
    info(() -> tr("access"), 6);
    info(() -> tr("commands"), 4);
    for (String cmd : Commands.examples) {
      String line = "/msg " + (playerName()) + " " + cmd;
      cell(
              total++,
              a,
              c,
              () -> line,
              6,
              null,
              () -> {
                minecraft.keyboardHandler.setClipboard(line);
                toast("copied");
              })
          .help(tr("copy"));
    }
  }

  void voicePage() {
    toggle(
        "Simple Voice Chat",
        () -> s.voice,
        () -> {
          s.voice = !s.voice;
          if (!s.voice) control().mute();
        });
    info(
        () ->
            tr("channel")
                + "   /   "
                + tr(control().state())
                + "    "
                + (control().playing() == null
                    ? tr("idle")
                    : tr("playing") + "  " + tr(control().playing())),
        5);
    slider("volume", s.volume, 0, 100, v -> s.volume = v);
    toggle("emotions", () -> s.emotions, () -> s.emotions = !s.emotions);
    toggle("joy", () -> s.happy, () -> s.happy = !s.happy);
    toggle("death", () -> s.sad, () -> s.sad = !s.sad);
    action("damage", 2, () -> go(5));
    info(() -> tr("test"), 4);
    for (int i = 0; i < 6; i += 2) {
      String l = Voice.sounds[i], r = Voice.sounds[i + 1];
      pair(l, 20 + i, () -> test(l), r, 21 + i, () -> test(r));
    }
  }

  void test(String name) {
    if (!control().play(name) && control().playing() == null) toast("noaudio");
  }

  void damagePage() {
    var keys = new ArrayList<>(List.of(Damage.keys));
    if (ready())
      subject()
          .level
          .registryAccess()
          .lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
          .keySet()
          .stream()
          .map(Object::toString)
          .filter(k -> !k.startsWith("minecraft:") && !Damage.groups.containsKey(k))
          .sorted()
          .forEach(keys::add);
    toggle("damage", () -> s.damage, () -> s.damage = !s.damage);
    info(
        () ->
            tr("sources")
                + "    "
                + keys.stream().filter(s.reactions::contains).count()
                + " / "
                + keys.size(),
        5);
    pair(
        "all",
        0,
        () -> {
          s.reactions.removeIf(k -> k.startsWith("!"));
          s.reactions.addAll(keys);
        },
        "none",
        0,
        s.reactions::clear);
    action(
        "default",
        0,
        () -> {
          s.reactions.clear();
          s.reactions.add("direct");
          s.damage = true;
        });

    input(
        total++,
        a,
        c,
        "search",
        query,
        52,
        v -> {
          query = v;
          s.scroll[tab] = 0;
          dirty = true;
        });
    toggle(
        "expand",
        () -> expanded,
        () -> {
          expanded = !expanded;
          dirty = true;
        });
    String q = query.toLowerCase(Locale.ROOT), prev = "";
    for (int i = 0; i < keys.size(); i++) {
      String key = keys.get(i),
          group =
              i < 4
                  ? "combat"
                  : i < 10 ? "natural" : i < 17 ? "periodic" : i < 19 ? "arcane" : "more";
      String label = i >= Damage.keys.length ? key : tr(key);
      String ids =
          key.equals("direct")
              ? "player_attack, mace_smash, spear"
              : String.join(
                  ", ",
                  Damage.groups.entrySet().stream()
                      .filter(e -> key.equals(e.getValue()))
                      .map(e -> e.getKey().substring(10))
                      .toList());
      if (!(label + " " + ids + " " + tr(group)).toLowerCase(Locale.ROOT).contains(q)) continue;
      if (!prev.equals(group)) {
        info(() -> tr(group), 4);
        prev = group;
      }
      String emotion = tr(i == 0 ? "angry" : "surprised");
      cell(
              total++,
              a,
              c,
              () -> label + "   ·   " + emotion,
              1,
              () -> s.reactions.contains(key),
              () -> {
                if (!s.reactions.remove(key)) s.reactions.add(key);
                Damage.groups.forEach(
                    (id, k) -> {
                      if (k.equals(key)) s.reactions.remove("!" + id);
                    });
              })
          .help(label + "   " + ids + (key.equals("magic") ? "   " + tr("unknown") : ""));
      if (expanded)
        for (var e : Damage.groups.entrySet())
          if (e.getValue().equals(key)) {
            String id = e.getKey(), off = "!" + id;
            cell(
                total++,
                a + 12,
                c - 12,
                () -> id,
                1,
                () -> s.reactions.contains(key) && !s.reactions.contains(off),
                () -> {
                  if (!s.reactions.contains(key)) {
                    s.reactions.add(key);
                    Damage.groups.forEach(
                        (sub, k) -> {
                          if (k.equals(key)) s.reactions.add("!" + sub);
                        });
                  }
                  if (!s.reactions.remove(off)) s.reactions.add(off);
                  if (Damage.groups.entrySet().stream()
                      .filter(v -> v.getValue().equals(key))
                      .allMatch(v -> s.reactions.contains("!" + v.getKey())))
                    s.reactions.remove(key);
                });
          }
    }
    info(() -> tr("unknown"), 4);
  }

  boolean ready() {
    return subject() != null && subject().ready();
  }

  private String hp() {
    return health(subject());
  }

  private static String health(Session who) {
    return who != null && who.ready()
        ? (int) Math.ceil(who.player.getHealth()) + " / " + (int) who.player.getMaxHealth() + " HP"
        : "— HP";
  }

  private static String profileStatus(Session who) {
    if (who == null || who.closed) return tr("offline");
    if (!who.ready()) return tr("waiting");
    if (!who.automation.reason.isEmpty() && profile(who).clicking) return tr(who.automation.reason);
    return tr(who == Tandem.active() ? "active" : "background");
  }

  private static String mode(Settings cfg, Settings.Channel ch) {
    if (!cfg.clicking || !ch.enabled) return tr("off");
    return ch.hold
        ? tr("shortHold")
        : ch.rate + " " + (ch.unit == 0 ? "CPS" : tr(ch.unit == 1 ? "ms" : "sec"));
  }

  String actions() {
    return summary(s);
  }

  static String summary(Settings cfg) {
    return tr("left")
        + " "
        + mode(cfg, cfg.left)
        + "    "
        + tr("right")
        + " "
        + mode(cfg, cfg.right);
  }

  void rowsPage() {
    switch (tab) {
      case 0 -> {
        rows = 7;
        row = 48;
        info(
            () ->
                tr("main")
                    + "   /   "
                    + (primary != null ? primary.user.getName() : minecraft.getUser().getName()),
            8);
        info(this::hp, 7);
        info(
            () -> "XYZ   /   " + (ready() ? subject().player.blockPosition().toShortString() : "—"),
            8);
        info(
            () ->
                tr("active")
                    + "   /   "
                    + (Tandem.active() == null ? "—" : Tandem.active().user.getName()),
            8);
        info(this::actions, 4);
        pair(
            connected || pending() ? "botOff" : "botOn",
            connected ? 3 : 2,
            () -> {
              if (live() || pending()) {
                stop();
              } else if (valid(draft)) start();
              else toast("nameError");
              dirty = true;
            },
            primary == null ? (parent == null ? "menu" : "visit") : "swap",
            0,
            () -> {
              if (live() && bot.ready()) {
                minecraft.gui.setScreen(parent);
                switchPlayer();
              } else toast("waiting");
            });
        action("halt", 3, BotDeck::halt);
      }
      case 3 -> remotePage();
      case 4 -> voicePage();
      case 5 -> damagePage();
      case 6 -> {
        if (!editMain) {
          cell(total, a, 180, () -> tr("name"), 6, null, () -> {});

          input(
              total++,
              a + 185,
              c - 185,
              "name",
              draft,
              16,
              v -> {
                draft = v;
                if (valid(v)) s.name = v;
              });
        }
        toggle("hud", () -> s.hud, () -> s.hud = !s.hud);
        toggle("motion", () -> s.reducedMotion, () -> s.reducedMotion = !s.reducedMotion);
        info(() -> tr("safe") + "   /   " + tr("safeHint"), 4);
        toggle("respawn", () -> s.respawn, () -> s.respawn = !s.respawn);
        if (!editMain) toggle("retryOn", () -> s.reconnect, () -> s.reconnect = !s.reconnect);
        toggle("health", () -> s.lowHealth, () -> s.lowHealth = !s.lowHealth);
        slider("limit", s.threshold, 1, 40, v -> s.threshold = v);
        info(() -> tr("hotkeys") + "  /  " + tr("keys"), 4);
        for (var k : List.of(panel, swap, click, halt))
          info(
              () ->
                  k.getTranslatedKeyMessage().getString()
                      + "    "
                      + Component.translatable(k.getName()).getString(),
              6);
      }
    }
  }

  final class NavigationPanel {
    void draw(boolean neon) {
      int x = neon ? 44 : 39, w = neon ? 202 : 216;
      if (neon) d.panel(32, 93, 226, 480, 29, d.base, mix(d.base, d.accent, .028), d.accent, 65);
      int j = 0;
      for (int t : new int[] {2, 0, 3, 4, 5, 6, 7}) {
        int y = (neon ? 108 : 96) + (j++) * (neon ? 65 : 70), h = neon ? 55 : 58;
        double v = heat(x, y, w, h);
        if (t == tab) d.lightBox(x, y, w, h, 16, 88);
        else
          d.panel(
              x,
              y,
              w,
              h,
              16,
              mix(d.tile, d.accent, v * .19),
              d.base,
              mix(d.edge, d.light, v),
              (int) (v * 45));
        int shift = pressedId.equals(x + "." + y) && now < pressUntil ? 2 : 0;
        d.icon(glyph[t], x + 14, y + 12 + shift, 32, t == tab ? WHITE : neon ? d.light : 0xe0dfe2);
        d.text(
            tr(tabs[t]), x + 57, y + (neon ? 19 : 29) + shift, w - 61, 2, t == 5 ? 16 : 18, WHITE);
        if (neon) d.text(tr(hints[t]), x + 57, y + 39, w - 62, 0, 13, t == tab ? WHITE : MUTED);
        hit(x, y, w, h, tr(tabs[t]), () -> go(t));
      }
    }
  }

  void account(int x, int y, int w, boolean main) {
    Session who = main ? primary : bot;
    boolean selected = editMain == main, ok = who != null && who.ready();
    String state = profileStatus(who);
    double v = heat(x, y, w, 58);
    d.panel(
        x,
        y,
        w,
        58,
        14,
        mix(d.tile, d.accent, selected ? .12 : v * .1),
        d.base,
        selected ? d.light : mix(d.edge, d.light, v),
        selected ? 27 : 0);
    d.icon(main ? "user" : "bot", x + 12, y + 13, 31, d.light);
    d.text(tr(main ? "main" : "bot"), x + 52, y + 17, w - 62, 2, 16, WHITE);
    int col = mix(MUTED, GREEN, anim.to("online" + main, ok ? 1 : 0));
    d.dot(x + 57, y + 40, 4, col);
    d.text(state, x + 70, y + 40, w - 78, 1, 14, col);
    hit(
        x,
        y,
        w,
        58,
        (who == null ? (main ? minecraft.getUser().getName() : settings.name) : who.user.getName())
            + "   /   "
            + state,
        () -> selectProfile(main));
  }

  void brand(int x, int y, int size) {
    d.text("Bot", x, y, 100, 4, size, WHITE);
    d.text("Deck", x + FontRenderer.width(d.g, "Bot", 4, size), y, 145, 4, size, d.accent);
  }

  void header(boolean neon) {
    if (neon) {
      Path2D p = new Path2D.Double();
      int r = round * 2 + 4;
      p.moveTo(18, 20 + r);
      p.quadTo(18, 20, 18 + r, 20);
      p.lineTo(288, 20);
      p.curveTo(332, 20, 324, 44, 362, 44);
      p.lineTo(1102 - r, 44);
      p.quadTo(1102, 44, 1102, 44 + r);
      p.lineTo(1102, 596 - r);
      p.quadTo(1102, 596, 1102 - r, 596);
      p.lineTo(18 + r, 596);
      p.quadTo(18, 596, 18, 596 - r);
      p.closePath();
      d.g.setColor(rgba(d.base, opacity * 255 / 100));
      d.g.fill(p);
      d.stroke(p, d.accent, line / 8f, 90);
      d.icon("cat", 62, 33, 46, d.light);
      brand(124, 45, 30);
      d.text("v0.6.0", 126, 70, 150, 5, 14, MUTED);
      d.line(280, 84, 307, 58, d.edge, 2);
      d.line(307, 58, 790, 58, d.edge, 1);
      d.panel(274, 96, 811, 405, 26, d.base, mix(d.base, d.accent, .034), d.edge, 16);
      d.panel(274, 512, 811, 68, 19, d.base, d.tile, d.edge, 10);
    } else {
      d.panel(18, 20, 1084, 576, 53, d.tile, d.base, d.accent, 85);
      d.line(34, 83, 1084, 83, d.edge, 1.3f);
      d.icon("logo", 66, 33, 39, d.light);
      brand(118, 52, 30);
      d.line(290, 39, 290, 65, d.edge, 1);
      d.text("Minecraft Mod Menu", 316, 52, 300, 1, 18, MUTED);
      d.panel(
          278,
          97,
          801,
          tab == 2 ? 480 : 408,
          38,
          d.base,
          mix(d.base, d.accent, .024),
          d.accent,
          50);
    }
    int cy = neon ? 68 : 51;
    d.icon("bars", 814, cy - 11, 22, d.light);
    d.text(playerName(), 846, cy, 169, 5, 16, WHITE);
    button.draw(1033, cy - 17, 37, 34, "close", "", false, tr("done"), this::onClose);
    nav.draw(neon);
    if (!neon && tab == 2) {
      brand(311, 135, 35);
      d.text(tr("click"), 313, 167, 310, 1, 18, MUTED);
      d.icon("target", 1001, 117, 48, d.accent);
    } else {
      d.icon(glyph[tab], 299, 110, 39, d.light);
      d.text(tr(tabs[tab]), 353, 120, 480, 3, 27, WHITE);
      d.text(tr(hints[tab]), 354, 144, 455, 0, 14, MUTED);
      if (neon) {
        for (int i = 0; i < 3; i++)
          d.line(730 + i * 11, 150, 780 + i * 11, 98, i == 2 ? d.accent : d.edge, 2);
        d.line(587, 150, 752, 150, d.edge, 1);
      }
    }
    if (neon && tab == 2) {
      d.card(864, 110, 200, 42);
      d.text(tr(s.clicking ? "enabled" : "disabled"), 879, 131, 110, 2, 16, WHITE);
      toggleControl.draw(1001, 131, s.clicking, "master");
      hit(864, 110, 200, 42, tr("click"), this::flip);
    } else if (tab != 2) {
      d.dot(878, 130, 5, ready() ? GREEN : MUTED);
      d.text(tr(ready() ? "online" : "offline"), 896, 130, 150, 2, 17, WHITE);
    }
  }

  void flip() {
    if (!s.clicking && !s.left.enabled && !s.right.enabled) {
      toast("choose");
      return;
    }
    s.clicking = !s.clicking;
  }

  void footer(boolean neon) {
    if (tab == 2 && !neon) {
      account(795, 327, 253, true);
      account(795, 398, 253, false);
      button.draw(
          307,
          490,
          741,
          65,
          s.clicking ? "stop" : "play",
          tr(s.clicking ? "stop" : "start").toUpperCase(Locale.ROOT),
          true,
          tr("click"),
          this::flip);
    } else {
      account(neon ? 286 : 298, 517, 184, true);
      account(neon ? 486 : 499, 517, 184, false);
      if (tab == 2) {
        button.draw(
            691,
            520,
            182,
            52,
            "play",
            tr("start"),
            !s.clicking,
            tr("start"),
            () -> {
              if (!s.clicking) flip();
            });
        button.draw(
            888,
            520,
            182,
            52,
            "stop",
            tr("stop"),
            s.clicking,
            tr("stop"),
            () -> s.clicking = false);
      } else {
        String value = editMain ? playerName() + "    /    " + health(subject()) : liveStatus();
        d.text(value, 706, 544, 340, 1, 16, MUTED);
        hit(703, 520, 350, 49, value, () -> {});
      }
    }
  }

  void channel(Settings.Channel ch, String key, int x, int y, int w, boolean neon) {
    String label = tr(key);
    int h = neon ? 132 : 91;
    d.card(x, y, w, h);
    d.icon(key.equals("left") ? "lmb" : "rmb", x + 13, y + 12, 28, d.light);
    d.text(label, x + 47, y + 26, 56, 2, 18, WHITE);
    toggleControl.draw(x + w - 68, y + 26, ch.enabled, key);
    hit(x, y, w, 49, label, () -> ch.enabled = !ch.enabled);
    dropdown(
        x + 105,
        y + 7,
        neon ? 137 : 113,
        new String[] {tr("press"), tr("hold")},
        ch.hold ? 1 : 0,
        i -> ch.hold = i == 1);
    if (ch.hold) {
      d.text(tr("vanilla"), x + 18, y + (neon ? 88 : 67), w - 30, 1, 16, MUTED);
      return;
    }
    int numX = neon ? x + 15 : x + 224;
    int numY = y + (neon ? 54 : 7);
    boxInput(
        numX,
        numY,
        78,
        39,
        "rate" + key,
        "" + ch.rate,
        ch.min() + " – " + ch.max(),
        5,
        true,
        v -> {
          try {
            int n = Integer.parseInt(v);
            if (n >= ch.min() && n <= ch.max()) ch.rate = n;
          } catch (NumberFormatException ignored) {
          }
        });
    dropdown(
        numX + 82,
        numY,
        neon ? 89 : 76,
        new String[] {"CPS", tr("ms"), tr("sec")},
        ch.unit,
        ch::setUnit);
    new Slider(
            neon ? x + 214 : x + 24, neon ? w - 244 : w - 48, ch.min(), ch.max(), n -> ch.rate = n)
        .draw(y + (neon ? 74 : 66), ch.rate, key);
    if (neon) {
      d.text(tr("rate"), x + 17, y + 111, 230, 0, 14, MUTED);
      d.text(ch.min() + " – " + ch.max(), x + w - 113, y + 111, 110, 5, 14, d.light);
    }
  }

  void feature(
      int x,
      int y,
      int w,
      int h,
      String icon,
      String label,
      String desc,
      boolean on,
      String id,
      Runnable fn) {
    d.card(x, y, w, h);
    d.icon(icon, x + 14, y + h / 2 - 14, 28, d.light);
    d.text(label, x + 53, y + h / 2 - (desc.isEmpty() ? 0 : 9), w - 133, 2, 16, WHITE);
    if (!desc.isEmpty()) d.text(desc, x + 53, y + h / 2 + 12, w - 126, 0, 13, MUTED);
    if (fn != null) {
      toggleControl.draw(x + w - 68, y + h / 2, on, id);
      hit(x, y, w, h, label, fn);
    } else d.dot(x + w - 28, y + h / 2, 5, on ? GREEN : MUTED);
  }

  void clickPage(boolean neon) {
    if (neon) {
      channel(s.left, "left", 291, 168, 382, true);
      channel(s.right, "right", 686, 168, 382, true);
      feature(
          291,
          314,
          382,
          73,
          "refill",
          tr("restock"),
          tr("bothHands"),
          s.refill,
          "refill",
          () -> s.refill = !s.refill);
      feature(686, 314, 382, 73, "window", tr("bg"), tr("bgDesc"), true, "", null);
      feature(291, 400, 382, 78, "speed", summary(s), tr("clickHint"), s.clicking, "", null);
      feature(686, 400, 382, 78, "bars", playerName(), profileStatus(subject()), ready(), "", null);
    } else {
      d.line(310, 185, 1045, 185, d.edge, 1);
      d.line(781, 204, 781, 453, d.edge, 1);
      channel(s.left, "left", 307, 198, 458, false);
      channel(s.right, "right", 307, 301, 458, false);
      feature(
          307,
          404,
          458,
          58,
          "refill",
          tr("refill"),
          "",
          s.refill,
          "refill",
          () -> s.refill = !s.refill);
      d.card(795, 198, 253, 118);
      d.icon("bars", 811, 209, 24, d.light);
      d.text(tr("status"), 846, 220, 186, 3, 19, WHITE);
      d.text(profileStatus(subject()), 814, 250, 218, 1, 16, ready() ? GREEN : MUTED);
      d.text(summary(s), 814, 275, 218, 5, 14, WHITE);
      d.text(tr("bg"), 814, 298, 188, 1, 14, MUTED);
      d.dot(1024, 297, 4, GREEN);
    }
  }

  final class ThemeEditor {
    void preview() {
      if (s.scroll[tab] != 0
          || field != null
          || drop != null
          || drag != null
          || now - hoverSince < 300000000L) return;
      for (int i = 0; i < 5; i++) {
        int x = a + i * 153;
        if (!hot(x, top, 145, 46)) continue;
        int l = Math.min(827, x), b = top + 52;
        boolean joined = i == 1 || i == 2;
        d.panel(l, b, 230, 128, 16, bases[i], bases[i], accents[i], 55);
        if (joined) d.panel(l + 10, b + 11, 54, 106, 10, bases[i], bases[i], accents[i], 18);
        for (int r = 0; r < 3; r++)
          d.panel(
              l + 15,
              b + 17 + 32 * r,
              44,
              26,
              7,
              r == 0 ? accents[i] : bases[i],
              bases[i],
              accents[i],
              r == 0 ? 44 : 0);
        d.text(names[i], l + 76, b + 29, 148, 3, 18, lights[i]);
        d.line(l + 79, b + 63, l + 207, b + 63, accents[i], 6);
        d.dot(l + 167, b + 63, 6, WHITE);
        d.panel(l + 76, b + 86, joined ? 63 : 138, 25, 7, accents[i], bases[i], lights[i], 38);
        if (joined) d.panel(l + 149, b + 86, 65, 25, 7, bases[i], bases[i], accents[i], 0);
      }
    }

    void draw() {
      int y = scroll.y(total++);
      if (y >= 0)
        for (int i = 0; i < 5; i++) {
          int j = i, x = a + i * 153;
          int color = accents[j];
          d.panel(
              x,
              y,
              145,
              46,
              11,
              mix(bases[i], color, .28),
              bases[i],
              theme == i ? lights[i] : color,
              theme == i ? 77 : 0);
          d.dot(x + 17, y + 23, 6, color);
          d.text(names[i], x + 31, y + 22, 111, 2, 16, WHITE);
          hit(x, y, 145, 46, names[i], () -> select(j));
        }
      y = scroll.y(total++);
      if (y >= 0) {
        boxInput(
            a,
            y,
            142,
            46,
            "hex",
            String.format("#%06X", accent()),
            "#RRGGBB",
            7,
            true,
            v -> {
              if (v.matches("#?[0-9A-Fa-f]{6}")) custom = Integer.parseInt(v.replace("#", ""), 16);
            });
        int[] colors = {
          0xff5757, 0xff8432, 0xffcd43, 0x9cee47, 0x3cdb8a, 0x29dbcb, 0x50beff, 0x5486ff, 0x9267ff,
          0xd32ce6, 0xff5eaf, 0xffffff
        };
        for (int i = 0; i < colors.length; i++) {
          int col = colors[i], x = a + 158 + i * 51;
          d.panel(
              x,
              y + 5,
              43,
              36,
              10,
              col,
              mix(col, 0, .26),
              accent() == col ? WHITE : col,
              accent() == col ? 50 : 0);
          hit(x, y, 45, 46, String.format("#%06X", col), () -> custom = col);
        }
      }
      slider("glow", glow, 0, 100, n -> glow = n);
      slider("opacity", opacity, 45, 100, n -> opacity = n);
      slider("radius", round, 0, 32, n -> round = n);
      slider("border", line, 5, 35, n -> line = n);
      toggle("blur", () -> blur, () -> blur = !blur);
      slider("uiScale", scale, 65, 135, n -> scale = n);
      slider("speed", speed, 30, 220, n -> speed = n);
      toggle(
          "anim",
          () -> animate,
          () -> {
            animate = !animate;
            if (animate) s.reducedMotion = false;
          });
      action("resetUi", 0, ThemeManager::reset);
      input(total, a, 456, "preset", preset, 24, v -> preset = v);
      cell(
          total++,
          a + 466,
          c - 466,
          () -> tr("store"),
          2,
          null,
          () -> {
            String n = preset.strip();
            if (n.isEmpty()) {
              toast("preset");
              return;
            }
            presets.put(n, pack());
            save();
            toast("stored");
          });
      presets.forEach(
          (n, val) -> {
            cell(
                total,
                a,
                c - 152,
                () -> n,
                0,
                null,
                () -> {
                  restore(val);
                  preset = n;
                });
            cell(total++, a + c - 144, 144, () -> tr("delete"), 3, null, () -> presets.remove(n));
          });
    }
  }

  public void extractBackground(GuiGraphicsExtractor g, int x, int y, float dt) {}

  public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
    now = System.nanoTime();
    if (blur && minecraft.level != null) {
      g.nextStratum();
      g.blurBeforeThisStratum();
    }
    g.fill(0, 0, width, height, 0x34030710);
    boolean neon = theme == 1 || theme == 2;
    float fit = Math.min(width / 1120f, height / 620f);
    float z =
        fit
            * (scale <= 100
                ? (neon ? .96f : .90f) * scale / 100f
                : (neon ? .96f : .90f) + (neon ? .04f : .1f) * (scale - 100) / 35f);
    int u = (int) ((mx - width * .5f) / z + 560), v = (int) ((my - height * .5f) / z + 310);
    if (dirty
        || surface.image == null
        || anim.active
        || u != px
        || v != py
        || now - lastDraw > 166000000L
        || closing) {
      lastDraw = now;
      dirty = false;
      px = u;
      py = v;
      hits.clear();
      total = 0;
      rows = 6;
      row = 55;
      connected = live();
      anim.begin(now, s.reducedMotion);
      double opening = anim.to("open", closing ? 0 : 1, 0), page = anim.to("tab", 1, 0);
      Graphics2D canvas =
          surface.begin(
              1120, 620, Math.clamp(minecraft.getWindow().getWidth() * fit / width, 1, 1.65));
      d.start(canvas, anim.color(accent()));
      header(neon);
      var m = canvas.getTransform();
      canvas.translate(0, 8 * (1 - page));
      canvas.setComposite(AlphaComposite.SrcOver.derive((float) (.45 + .55 * page)));
      if (tab == 2) clickPage(neon);
      else {
        if (tab == 7) editor.draw();
        else rowsPage();
        scroll.finish();
      }
      canvas.setComposite(AlphaComposite.SrcOver);
      canvas.setTransform(m);
      footer(neon);
      if (drop != null) drop.draw();
      tooltip.draw();
      if (tab == 7) editor.preview();
      if (opening < 1) {
        canvas.setComposite(AlphaComposite.DstIn);
        canvas.setColor(rgba(0, (int) (255 * opening)));
        canvas.fillRect(0, 0, 1120, 620);
      }
      surface.upload(canvas);
    }
    zoom = z * (float) (.955 + .045 * anim.values.getOrDefault("open", 1d));
    x0 = (width - 1120 * zoom) / 2;
    y0 = (height - 620 * zoom) / 2;
    surface.show(g, x0, y0, zoom, 1120, 620);
  }

  static final UiSurface overlay = new UiSurface("profiles");
  static String oldHud = "";

  public static void hud(GuiGraphicsExtractor g) {
    var mc = Minecraft.getInstance();
    if (mc.player == null || mc.gui.screen() != null) return;
    var lines = new ArrayList<String>();
    for (Session who : new Session[] {primary, bot})
      if (who != null && profile(who).hud) {
        lines.add(who.user.getName() + "   /   " + health(who));
        lines.add(profileStatus(who) + "   ·   " + summary(profile(who)));
      }
    if (lines.isEmpty()) {
      if (overlay.image != null) overlay.close();
      oldHud = "";
      return;
    }
    String key = lines.toString() + pack();
    int h = lines.size() * 34;
    if (!oldHud.equals(key) || overlay.image == null) {
      oldHud = key;
      var d = new RoundedRenderer();
      var gg = overlay.begin(352, h, 1.5);
      d.start(gg, accent());
      for (int i = 0; i < lines.size(); i += 2) {
        int y = i * 34;
        d.card(2, y + 2, 347, 62);
        d.text(lines.get(i), 16, y + 20, 320, 2, 17, WHITE);
        d.text(lines.get(i + 1), 16, y + 44, 319, 5, 14, d.light);
      }
      overlay.upload(gg);
    }
    overlay.show(g, 5, 5, Math.min(.65f, g.guiWidth() / 650f), 352, h);
  }
}
