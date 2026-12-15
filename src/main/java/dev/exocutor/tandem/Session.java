package dev.exocutor.tandem;

import java.util.UUID;
import net.minecraft.client.User;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.Connection;

public final class Session {
  public final dev.botdeck.Automation automation = new dev.botdeck.Automation();
  public final net.minecraft.client.player.ClientInput idle =
      new net.minecraft.client.player.ClientInput();
  public volatile boolean dialing;
  public int clickDelay, missTime;
  public final UUID id = UUID.randomUUID();
  public final User user;
  public final Gui gui;
  public final ProfileKeyPairManager keys;
  public final ServerData server;
  public final RenderContext render;
  public volatile Connection connection;
  public ClientLevel level;
  public LocalPlayer player;
  public MultiPlayerGameMode gameMode;
  public RegistryTags tags;
  public int viewDistance = 3;
  public volatile String status = "";
  public volatile boolean closed;
  public boolean unexpectedDisconnect;

  public Session(
      User var1, Gui var2, ProfileKeyPairManager var3, ServerData var4, RenderContext var5) {
    this.user = var1;
    this.gui = var2;
    this.keys = var3;
    this.server = var4;
    this.render = var5;
  }

  public boolean ready() {
    return !this.closed
        && this.player != null
        && this.level != null
        && this.connection != null
        && this.connection.isConnected()
        && this.player.connection.hasClientLoaded();
  }

  @Override
  public String toString() {
    return "Session[" + this.user.getName() + ", " + this.id + "]";
  }
}
