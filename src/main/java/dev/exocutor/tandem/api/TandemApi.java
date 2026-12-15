package dev.exocutor.tandem.api;

import dev.exocutor.tandem.Tandem;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class TandemApi {
  public static final List<AccountProvider> PROVIDERS = new CopyOnWriteArrayList<>();
  public static final List<Consumer<UUID>> SWITCH_LISTENERS = new CopyOnWriteArrayList<>();

  private TandemApi() {}

  public static void register(AccountProvider var0) {
    if (PROVIDERS.stream().anyMatch(var1 -> var1.id().equals(var0.id()))) {
      throw new IllegalArgumentException("Duplicate account provider: " + var0.id());
    } else {
      PROVIDERS.add(var0);
    }
  }

  public static List<TandemApi.SessionInfo> sessions() {
    return Tandem.sessions().stream()
        .map(
            var0 ->
                new TandemApi.SessionInfo(
                    var0.id, var0.user.getName(), var0.ready(), var0 == Tandem.active()))
        .toList();
  }

  public static void select(UUID var0) {
    Tandem.client()
        .execute(
            () ->
                Tandem.sessions().stream()
                    .filter(var1 -> var1.id.equals(var0))
                    .findFirst()
                    .ifPresent(Tandem::select));
  }

  public record SessionInfo(UUID id, String name, boolean ready, boolean active) {}
}
