package dev.exocutor.tandem.ui;

import com.mojang.authlib.services.MinecraftServicesDiscoveryService;
import dev.exocutor.tandem.Config;
import dev.exocutor.tandem.Session;
import dev.exocutor.tandem.Tandem;
import dev.exocutor.tandem.api.AccountProvider;
import dev.exocutor.tandem.api.TandemApi;
import java.net.URI;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.User;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerData.Type;
import net.minecraft.network.chat.Component;

public final class AccountScreen extends Screen {
  private final Screen parent;
  private EditBox address;
  private EditBox name;
  private String serverText = "";
  private String nameText = "";
  private Component status = Tandem.takeStatus();
  private int page;
  private boolean busy;
  private boolean cancelled;
  private CompletableFuture<?> pending;

  public AccountScreen(Screen var1) {
    super(Component.literal("Tandem"));
    this.parent = var1;
  }

  protected void init() {
    Tandem.trackCurrent();
    int var1 = Math.min(310, this.width - 20);
    int var2 = (this.width - var1) / 2;
    if (this.serverText.isBlank() && Tandem.active() != null && Tandem.active().server != null) {
      this.serverText = Tandem.active().server.ip;
    }

    this.address =
        (EditBox)
            this.addRenderableWidget(
                new EditBox(
                    this.font, var2, 36, var1, 20, Component.translatable("tandem.server")));
    this.address.setHint(Component.translatable("tandem.server"));
    this.address.setMaxLength(255);
    this.address.setValue(this.serverText);
    this.address.setResponder(var1x -> this.serverText = var1x);
    this.name =
        (EditBox)
            this.addRenderableWidget(
                new EditBox(
                    this.font, var2, 64, var1 - 84, 20, Component.translatable("tandem.nickname")));
    this.name.setHint(Component.translatable("tandem.nickname"));
    this.name.setMaxLength(16);
    this.name.setValue(this.nameText);
    this.name.setResponder(var1x -> this.nameText = var1x);
    if (TandemApi.PROVIDERS.isEmpty()) {
      this.name.setTooltip(Tooltip.create(Component.translatable("tandem.ias_hint")));
    }

    Button var3 =
        (Button)
            this.addRenderableWidget(
                Button.builder(
                        Component.translatable("tandem.join"),
                        var1x -> {
                          try {
                            User var2x = Tandem.offline(this.name.getValue());
                            if (!Config.offlineNames.contains(var2x.getName())) {
                              Config.offlineNames.add(var2x.getName());
                              Config.save();
                            }

                            this.connect(var2x, ProfileKeyPairManager.EMPTY_KEY_MANAGER);
                          } catch (RuntimeException var3x) {
                            this.status = Component.translatable(var3x.getMessage());
                          }
                        })
                    .bounds(var2 + var1 - 80, 64, 80, 20)
                    .build());
    var3.active = !this.busy;
    ArrayList var4 = new ArrayList();

    for (Session var6 : Tandem.sessions()) {
      var4.add(
          new AccountScreen.RunnableRow(
              var6.user.getName()
                  + (var6.server == null ? "" : " — " + var6.server.ip)
                  + (var6 == Tandem.active()
                      ? " (" + Component.translatable("tandem.active").getString() + ")"
                      : ""),
              () -> {
                Tandem.select(var6);
                this.minecraft.gui.setScreen(null);
              },
              () -> {
                Tandem.disconnect(var6);
                this.rebuildWidgets();
              }));
    }

    User var13 = this.minecraft.getUser();
    ProfileKeyPairManager var14 = this.minecraft.getProfileKeyPairManager();
    var4.add(
        new AccountScreen.RunnableRow(
            Component.translatable("tandem.connect_as", new Object[] {var13.getName()}).getString(),
            () -> this.connect(var13, var14),
            null));

    for (AccountProvider var8 : TandemApi.PROVIDERS) {
      for (AccountProvider.Account var10 : var8.accounts()) {
        var4.add(
            new AccountScreen.RunnableRow(
                var10.name() + "  [" + var8.id() + "]",
                () -> this.authenticate(var8, var10),
                null));
      }
    }

    for (String var17 : Config.offlineNames) {
      var4.add(
          new AccountScreen.RunnableRow(
              var17,
              () -> this.connect(Tandem.offline(var17), ProfileKeyPairManager.EMPTY_KEY_MANAGER),
              () -> {
                Config.offlineNames.remove(var17);
                Config.save();
                this.rebuildWidgets();
              }));
    }

    int var16 = Math.max(1, (this.height - 194) / 24);
    int var18 = Math.max(1, (var4.size() + var16 - 1) / var16);
    this.page = Math.min(this.page, var18 - 1);

    for (int var19 = 0; var19 < var16 && this.page * var16 + var19 < var4.size(); var19++) {
      AccountScreen.RunnableRow var20 =
          (AccountScreen.RunnableRow) var4.get(this.page * var16 + var19);
      int var11 = 96 + var19 * 24;
      Button var12 =
          (Button)
              this.addRenderableWidget(
                  Button.builder(Component.literal(var20.name), var1x -> var20.action.run())
                      .bounds(var2, var11, var1 - (var20.remove == null ? 0 : 25), 20)
                      .build());
      var12.active = !this.busy;
      if (var20.remove != null) {
        this.addRenderableWidget(
            Button.builder(Component.literal("×"), var1x -> var20.remove.run())
                .bounds(var2 + var1 - 21, var11, 21, 20)
                .build());
      }
    }

    if (var18 > 1) {
      this.addRenderableWidget(
          Button.builder(
                  Component.literal("<"),
                  var2x -> {
                    this.page = Math.floorMod(this.page - 1, var18);
                    this.rebuildWidgets();
                  })
              .bounds(var2, this.height - 72, 25, 20)
              .build());
      this.addRenderableWidget(
          Button.builder(
                  Component.literal(">"),
                  var2x -> {
                    this.page = (this.page + 1) % var18;
                    this.rebuildWidgets();
                  })
              .bounds(var2 + var1 - 25, this.height - 72, 25, 20)
              .build());
    }

    if (TandemApi.PROVIDERS.stream().anyMatch(var0 -> var0.id().equals("ias"))) {
      this.addRenderableWidget(
          Button.builder(
                  Component.translatable("tandem.microsoft_accounts"),
                  var1x -> {
                    try {
                      Screen var2x =
                          (Screen)
                              Class.forName("ru.vidtu.ias.screen.AccountScreen")
                                  .getConstructor(Screen.class)
                                  .newInstance(this);
                      this.minecraft.gui.setScreen(var2x);
                    } catch (ReflectiveOperationException var3x) {
                      this.status = Component.translatable("tandem.auth_failed");
                    }
                  })
              .bounds(var2 + 29, this.height - 72, var1 - 58, 20)
              .build());
    }

    this.addRenderableWidget(
        Button.builder(
                Component.translatable(
                    "tandem.animations",
                    new Object[] {
                      Component.translatable(Config.animations ? "options.on" : "options.off")
                    }),
                var1x -> {
                  Config.animations = !Config.animations;
                  Config.save();
                  this.rebuildWidgets();
                })
            .bounds(var2, this.height - 48, var1 / 2 - 2, 20)
            .build());
    this.addRenderableWidget(
        Button.builder(Component.translatable("gui.done"), var1x -> this.onClose())
            .bounds(var2 + var1 / 2 + 2, this.height - 48, var1 / 2 - 2, 20)
            .build());
    this.addRenderableWidget(
        Button.builder(
                Component.translatable("tandem.sponsor"),
                ConfirmLinkScreen.confirmLink(this, URI.create("https://launcher.ctf.mom")))
            .bounds(var2, this.height - 24, var1, 20)
            .build());
  }

  private void authenticate(AccountProvider var1, AccountProvider.Account var2) {
    if (!this.busy) {
      this.busy = true;
      this.status = Component.translatable("tandem.authenticating");
      this.rebuildWidgets();
      CompletableFuture<User> var3 = var1.authenticate(var2);
      this.pending = var3;
      var3.<SimpleEntry<User, ProfileKeyPairManager>>thenApply(
              var2x -> {
                ProfileKeyPairManager var3x =
                    var2.online()
                        ? ProfileKeyPairManager.create(
                            MinecraftServicesDiscoveryService.create(this.minecraft.getProxy())
                                .createUserApiService(var2x.getAccessToken()),
                            var2x,
                            this.minecraft.gameDirectory.toPath())
                        : ProfileKeyPairManager.EMPTY_KEY_MANAGER;
                return new SimpleEntry<>(var2x, var3x);
              })
          .whenComplete(
              (var1x, var2x) ->
                  this.minecraft.execute(
                      () -> {
                        if (!this.cancelled) {
                          this.busy = false;
                          if (var2x != null) {
                            this.status = Component.translatable("tandem.auth_failed");
                            this.rebuildWidgets();
                          } else {
                            this.connect(
                                (User) var1x.getKey(), (ProfileKeyPairManager) var1x.getValue());
                          }
                        }
                      }));
    }
  }

  private void connect(User var1, ProfileKeyPairManager var2) {
    if (this.serverText.isBlank()) {
      this.status = Component.translatable("tandem.enter_server");
    } else {
      try {
        Tandem.connect(var1, var2, new ServerData("Tandem", this.serverText, Type.OTHER));
      } catch (RuntimeException var4) {
        this.status = Component.translatable(var4.getMessage());
      }
    }
  }

  public void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
    super.extractRenderState(var1, var2, var3, var4);
    var1.centeredText(this.font, this.title, this.width / 2, 16, -1);
    int var5 = Math.min(310, this.width - 20);
    var1.textWithWordWrap(
        this.font, this.status, (this.width - var5) / 2, this.height - 96, var5, -21846);
  }

  public void onClose() {
    this.cancelled = true;
    if (this.pending != null && !this.pending.isDone()) {
      this.pending.cancel(false);
    }

    this.minecraft.gui.setScreen(this.parent);
  }

  public boolean isPauseScreen() {
    return false;
  }

  private record RunnableRow(String name, Runnable action, Runnable remove) {}
}
