package oogasalad.network.protocol;

import java.util.ArrayList;
import java.util.List;

/**
 * @author Lydia Jung
 */
public final class LobbySnapshot {

  private List<LobbyPlayerEntry> players = new ArrayList<>();
  private String hostPlayerId;

  public List<LobbyPlayerEntry> getPlayers() {
    return players;
  }

  public void setPlayers(List<LobbyPlayerEntry> players) {
    this.players = players != null ? players : new ArrayList<>();
  }

  public String getHostPlayerId() {
    return hostPlayerId;
  }

  public void setHostPlayerId(String hostPlayerId) {
    this.hostPlayerId = hostPlayerId;
  }
}
