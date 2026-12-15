package dev.botdeck;

import java.util.*;

final class Damage {
  static final Map<String, String> groups = new LinkedHashMap<>();

  static void add(String key, String ids) {
    for (String id : ids.split(" ")) groups.put("minecraft:" + id, key);
  }

  static {
    add("mob", "mob_attack mob_attack_no_aggro sting sonic_boom spear");
    add(
        "projectile",
        "arrow mob_projectile fireball unattributed_fireball thrown trident spit wind_charge"
            + " wither_skull");
    add("blast", "explosion fireworks player_explosion bad_respawn_point");
    add("fall", "fall ender_pearl");
    add("sharp", "stalagmite");
    add("flight", "fly_into_wall");
    add("blocks", "falling_anvil falling_block falling_stalactite");
    add("thorn", "cactus sweet_berry_bush");
    add("lightning", "lightning_bolt");
    add("flame", "in_fire on_fire campfire");
    add("lava", "lava");
    add("magma", "hot_floor sulfur_cube_hot");
    add("drown", "drown");
    add("wall", "in_wall");
    add("freeze", "freeze");
    add("hunger", "starve");
    add("magic", "magic indirect_magic dragon_breath");
    add("wither", "wither");
    add("void", "out_of_world");
    add("other", "cramming dry_out outside_border thorns");
  }

  static String group(String type) {
    return groups.getOrDefault(type, type);
  }

  static final String[] keys = {
    "direct",
    "mob",
    "projectile",
    "blast",
    "fall",
    "sharp",
    "flight",
    "blocks",
    "thorn",
    "lightning",
    "flame",
    "lava",
    "magma",
    "drown",
    "wall",
    "freeze",
    "hunger",
    "magic",
    "wither",
    "void",
    "other"
  };
}
