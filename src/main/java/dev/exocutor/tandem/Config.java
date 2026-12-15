package dev.exocutor.tandem;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

public final class Config {
  public static final List<String> offlineNames = new ArrayList<>();
  public static int maxSessions = 4;
  public static boolean animations = true;

  private static Path path() {
    return Tandem.client().gameDirectory.toPath().resolve("config/tandem.properties");
  }

  public static void load() {
    if (Files.exists(path())) {
      try (BufferedReader var0 = Files.newBufferedReader(path())) {
        Properties var1 = new Properties();
        var1.load(var0);
        maxSessions =
            Math.clamp((long) Integer.parseInt(var1.getProperty("maxSessions", "4")), 2, 8);
        animations = Boolean.parseBoolean(var1.getProperty("animations", "true"));

        for (String var5 : var1.getProperty("offlineNames", "").split(",")) {
          if (var5.matches("[A-Za-z0-9_]{3,16}")) {
            offlineNames.add(var5);
          }
        }
      } catch (Exception var8) {
        Tandem.LOG.warn("Could not read Tandem settings: {}", var8.getClass().getSimpleName());
      }
    }
  }

  public static void save() {
    try {
      Files.createDirectories(path().getParent());
      Properties var0 = new Properties();
      var0.setProperty("maxSessions", maxSessions + "");
      var0.setProperty("animations", animations + "");
      var0.setProperty("offlineNames", String.join(",", offlineNames));
      Path var1 = path().resolveSibling("tandem.properties.tmp");

      try (BufferedWriter var2 = Files.newBufferedWriter(var1)) {
        var0.store(var2, "Tandem");
      }

      Files.move(var1, path(), StandardCopyOption.REPLACE_EXISTING);
    } catch (IOException var7) {
      Tandem.LOG.warn("Could not save Tandem settings: {}", var7.getClass().getSimpleName());
    }
  }
}
