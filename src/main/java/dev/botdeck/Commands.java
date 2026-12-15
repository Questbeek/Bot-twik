package dev.botdeck;

import java.util.*;
import java.util.regex.Pattern;

final class Commands {
  static final String[] examples = {
    "sit",
    "point",
    "clicker-L-500-click",
    "clicker-R-10-click",
    "clicker-L-hold",
    "clicker-R-hold",
    "clicker-off",
    "shift-on",
    "shift-off",
    "mount-cart",
    "mount-boat",
    "myr",
    "meow"
  };
  static final String invalid = "Мои лапки запутались D;";
  static final Pattern pattern = Pattern.compile("clicker-([lr])(?:-([0-9]{1,3}))?-(click|hold)");

  static String click(Settings s, String cmd) {
    if (cmd.equals("clicker-off")) {
      s.clicking = s.left.enabled = s.right.enabled = false;
      return "Автокликер выключен";
    }
    var m = pattern.matcher(cmd);
    if (!m.matches()) return invalid;
    boolean hold = m.group(3).equals("hold");
    int cps = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
    if ((!hold || m.group(2) != null) && (cps < 1 || cps > 500)) return invalid;
    var ch = m.group(1).equals("l") ? s.left : s.right;
    if (!hold) {
      ch.unit = 0;
      ch.rate = cps;
    }
    ch.hold = hold;
    ch.enabled = s.clicking = true;
    return "Автокликер включен";
  }

  static boolean permitted(Settings s, UUID owner, UUID self, UUID id) {
    return s.remote
        && id != null
        && !id.equals(self)
        && (id.equals(owner) || s.trusted.containsKey(id));
  }
}
