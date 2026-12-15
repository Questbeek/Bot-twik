package dev.exocutor.tandem;

import dev.exocutor.tandem.api.AccountProvider;
import dev.exocutor.tandem.api.TandemApi;
import dev.exocutor.tandem.ui.PasswordScreen;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.User;

public final class IasProvider implements AccountProvider {
  private final Class<?> accountClass = Class.forName("ru.vidtu.ias.account.Account");
  private final Class<?> handlerClass = Class.forName("ru.vidtu.ias.auth.handlers.LoginHandler");
  private final Class<?> storageClass = Class.forName("ru.vidtu.ias.config.IASStorage");

  private IasProvider() throws ClassNotFoundException {}

  public static void install() {
    try {
      TandemApi.register(new IasProvider());
    } catch (ClassNotFoundException var1) {
    } catch (RuntimeException | LinkageError var2) {
      Tandem.LOG.warn("IAS integration unavailable: {}", var2.getClass().getSimpleName());
    }
  }

  @Override
  public String id() {
    return "ias";
  }

  private List<?> entries() throws ReflectiveOperationException {
    return (List<?>) this.storageClass.getField("ACCOUNTS").get(null);
  }

  @Override
  public List<AccountProvider.Account> accounts() {
    try {
      ArrayList var1 = new ArrayList();

      for (Object var3 : this.entries()) {
        var1.add(
            new AccountProvider.Account(
                this.id(),
                (UUID) this.accountClass.getMethod("uuid").invoke(var3),
                (String) this.accountClass.getMethod("name").invoke(var3),
                (Boolean) this.accountClass.getMethod("canLogin").invoke(var3)));
      }

      return var1;
    } catch (ReflectiveOperationException var4) {
      return List.of();
    }
  }

  @Override
  public CompletableFuture<User> authenticate(AccountProvider.Account var1) {
    CompletableFuture var2 = new CompletableFuture();
    CompletableFuture.runAsync(
        () -> {
          try {
            Object var3 = null;

            for (Object var5 : this.entries()) {
              if (var1.uuid().equals(this.accountClass.getMethod("uuid").invoke(var5))) {
                var3 = var5;
                break;
              }
            }

            if (var3 == null) {
              throw new IllegalArgumentException("Account unavailable");
            }

            Object var7 =
                Proxy.newProxyInstance(
                    this.handlerClass.getClassLoader(),
                    new Class[] {this.handlerClass},
                    (var1xx, var2xx, var3x) -> {
                      String var4 = var2xx.getName();

                      return switch (var4) {
                        case "cancelled" -> {
                          Boolean var16 = var2.isCancelled();
                          yield var16;
                        }
                        case "stage" -> {
                          Object var15 = null;
                          yield var15;
                        }
                        case "password" -> {
                          CompletableFuture var17 = new CompletableFuture();
                          Tandem.client()
                              .execute(
                                  () ->
                                      Tandem.client()
                                          .gui
                                          .setScreen(
                                              new PasswordScreen(
                                                  Tandem.client().gui.screen(), var17)));
                          yield var17;
                        }
                        case "success" -> {
                          Object var7x = var3x[0];
                          Class var8 = var7x.getClass();
                          if (Boolean.TRUE.equals(var3x[1])) {
                            try {
                              Class.forName("ru.vidtu.ias.IAS")
                                  .getMethod("saveStorage")
                                  .invoke(null);
                            } catch (ReflectiveOperationException var10) {
                              Tandem.LOG.warn(
                                  "IAS account storage could not be saved: {}",
                                  var10.getClass().getSimpleName());
                            }
                          }

                          User var9 =
                              new User(
                                  (String) var8.getMethod("name").invoke(var7x),
                                  (UUID) var8.getMethod("uuid").invoke(var7x),
                                  (String) var8.getMethod("token").invoke(var7x),
                                  Optional.empty(),
                                  Optional.empty());
                          var2.complete(var9);
                          Object var14 = null;
                          yield var14;
                        }
                        case "error" -> {
                          var2.completeExceptionally((Throwable) var3x[0]);
                          Object var13 = null;
                          yield var13;
                        }
                        case "toString" -> {
                          String var12 = "TandemLoginHandler";
                          yield var12;
                        }
                        case "hashCode" -> {
                          Integer var11 = System.identityHashCode(var1xx);
                          yield var11;
                        }
                        case "equals" -> {
                          Boolean var6x = var1xx == var3x[0];
                          yield var6x;
                        }
                        default -> throw new UnsupportedOperationException(var2xx.getName());
                      };
                    });
            this.accountClass
                .getMethod("login", this.handlerClass, Runnable.class)
                .invoke(var3, var7, null);
          } catch (Exception var6) {
            var2.completeExceptionally(var6);
          }
        });
    return var2;
  }
}
