package oogasalad.network.protocol;

import java.util.Objects;

/**
 * @author Lydia Jung
 */
public final class LobbyPlayerEntry {

  private String playerId;
  private boolean host;

  public LobbyPlayerEntry() {}

  public LobbyPlayerEntry(String playerId, boolean host) {
    this.playerId = Objects.requireNonNull(playerId, "playerId");
    this.host = host;
  }

  public String getPlayerId() {
    return playerId;
  }

  public void setPlayerId(String playerId) {
    this.playerId = playerId;
  }

  public boolean isHost() {
    return host;
  }

  public void setHost(boolean host) {
    this.host = host;
  }
}
