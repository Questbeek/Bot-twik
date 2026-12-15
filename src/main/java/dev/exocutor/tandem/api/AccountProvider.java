package dev.exocutor.tandem.api;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.User;

public interface AccountProvider {
  String id();

  List<AccountProvider.Account> accounts();

  CompletableFuture<User> authenticate(AccountProvider.Account var1);

  public record Account(String provider, UUID uuid, String name, boolean online) {}
}
