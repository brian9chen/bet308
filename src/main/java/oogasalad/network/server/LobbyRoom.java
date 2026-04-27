package oogasalad.network.server;

import com.google.gson.JsonObject;
import java.io.BufferedWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.logging.Logger;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.model.runtime.GameState;
import oogasalad.network.NetworkJson;
import oogasalad.network.protocol.ClientRuntimeStateSnapshot;
import oogasalad.network.protocol.LobbyPlayerEntry;
import oogasalad.network.protocol.LobbySnapshot;

/**
 * @author Lydia Jung
 */
public final class LobbyRoom {

  private static final Logger LOG = Logger.getLogger(LobbyRoom.class.getName());

  private final PathHolder definitionPath;
  private final GameDefinition definition;
  private final String definitionJson;
  private final List<ConnectedPlayer> players = new ArrayList<>();
  private final Object roomLock = new Object();

  private AuthoredGameEngine engine;

  public LobbyRoom(PathHolder definitionPath, GameDefinition definition, String definitionJson) {
    this.definitionPath = Objects.requireNonNull(definitionPath);
    this.definition = Objects.requireNonNull(definition);
    this.definitionJson = Objects.requireNonNull(definitionJson);
  }

  public PathHolder definitionPath() {
    return definitionPath;
  }

  public ConnectedPlayer register(String displayName, BufferedWriter out) {
    synchronized (roomLock) {
      if (engine != null) {
        throw new IllegalStateException("Game already started");
      }
      String name = displayName.trim();
      if (name.isEmpty()) {
        throw new IllegalArgumentException("Empty name");
      }
      for (ConnectedPlayer p : players) {
        if (p.playerId.equals(name)) {
          throw new IllegalArgumentException("Name already taken");
        }
      }
      int max = maxHumans();
      if (players.size() >= max) {
        throw new IllegalArgumentException("Lobby is full (" + max + " players)");
      }

      ConnectedPlayer cp = new ConnectedPlayer(name, out);
      players.add(cp);
      LOG.info(
          "Lobby: "
              + name
              + " joined (host="
              + isHost(cp)
              + "), size="
              + players.size());
      return cp;
    }
  }

  private int maxHumans() {
    GameMeta meta = definition.meta();
    if (meta != null && meta.maxPlayers() > 0) {
      return meta.maxPlayers();
    }
    return 8;
  }

  private int minHumans() {
    GameMeta meta = definition.meta();
    if (meta != null && meta.minPlayers() > 0) {
      return meta.minPlayers();
    }
    return 1;
  }

  public void removePlayerIfLobby(ConnectedPlayer cp) {
    synchronized (roomLock) {
      if (engine != null) {
        return;
      }
      players.remove(cp);
      LOG.info("Lobby: " + cp.playerId + " left, size=" + players.size());
      broadcastLobbyUpdate();
    }
  }

  public void requestStart(String requesterId) throws IOException {
    synchronized (roomLock) {
      if (engine != null) {
        return;
      }
      if (players.isEmpty() || !players.get(0).playerId.equals(requesterId)) {
        throw new IllegalStateException("Only the host can start the game");
      }
      if (players.size() < minHumans()) {
        throw new IllegalStateException("Need at least " + minHumans() + " players");
      }

      List<String> humanOrder = players.stream().map(p -> p.playerId).toList();
      engine =
          new AuthoredGameEngine(definition, humanOrder, new Random());
      engine.addStateListener(this::broadcastGameState);

      for (ConnectedPlayer p : players) {
        JsonObject gameStarted = new JsonObject();
        gameStarted.addProperty("type", "gameStarted");
        gameStarted.addProperty("playerId", p.playerId);
        gameStarted.addProperty("definitionJson", definitionJson);
        gameStarted.add(
            "allHumanPlayerIds", NetworkJson.gson().toJsonTree(humanOrder));
        writeLine(p.out, gameStarted.toString());
      }

      engine.start();
    }
  }

  private void broadcastGameState(GameState gs) {
    AuthoredGameEngine eng = engine;
    if (eng == null) {
      return;
    }
    List<ConnectedPlayer> copy;
    synchronized (roomLock) {
      copy = new ArrayList<>(players);
    }
    for (ConnectedPlayer p : copy) {
      try {
        pushState(p.out, p.playerId, eng, gs);
      } catch (IOException e) {
        LOG.warning("Push state failed for " + p.playerId + ": " + e.getMessage());
      }
    }
  }

  private static void pushState(
      BufferedWriter out, String viewerId, AuthoredGameEngine eng, GameState gs)
      throws IOException {
    ClientRuntimeStateSnapshot snap = VisibleStateBuilder.build(gs, eng, viewerId);
    JsonObject envelope = new JsonObject();
    envelope.addProperty("type", "state");
    envelope.add("snapshot", NetworkJson.gson().toJsonTree(snap));
    writeLine(out, envelope.toString());
  }

  public void handleAction(String playerId, String actionName, Map<String, Object> data) {
    synchronized (roomLock) {
      if (engine == null) {
        return;
      }
      if (!engine.isAwaitingInput()) {
        return;
      }
      if (!Objects.equals(playerId, engine.pendingPlayerId())) {
        return;
      }
      engine.handleAction(actionName, data);
    }
  }

  public void broadcastLobbyUpdate() {
    LobbySnapshot snap = buildSnapshot();
    JsonObject envelope = new JsonObject();
    envelope.addProperty("type", "lobbyUpdate");
    envelope.add("lobby", NetworkJson.gson().toJsonTree(snap));
    String line = envelope.toString();
    for (ConnectedPlayer p : new ArrayList<>(players)) {
      try {
        writeLine(p.out, line);
      } catch (IOException e) {
        LOG.fine("Lobby broadcast skip: " + p.playerId);
      }
    }
  }

  LobbySnapshot buildSnapshot() {
    LobbySnapshot snap = new LobbySnapshot();
    String hostId = players.isEmpty() ? null : players.get(0).playerId;
    snap.setHostPlayerId(hostId);
    List<LobbyPlayerEntry> entries = new ArrayList<>();
    for (ConnectedPlayer p : players) {
      entries.add(new LobbyPlayerEntry(p.playerId, isHost(p)));
    }
    snap.setPlayers(entries);
    return snap;
  }

  private boolean isHost(ConnectedPlayer p) {
    return !players.isEmpty() && players.get(0) == p;
  }

  void sendLobbyJoined(ConnectedPlayer cp) throws IOException {
    LobbySnapshot snap = buildSnapshot();
    JsonObject o = new JsonObject();
    o.addProperty("type", "lobbyJoined");
    o.addProperty("yourPlayerId", cp.playerId);
    o.addProperty("youAreHost", isHost(cp));
    o.add("lobby", NetworkJson.gson().toJsonTree(snap));
    writeLine(cp.out, o.toString());
  }

  private static void writeLine(BufferedWriter out, String line) throws IOException {
    out.write(line);
    out.write('\n');
    out.flush();
  }

  public record PathHolder(java.nio.file.Path path) {
    public java.nio.file.Path fileName() {
      return path.getFileName();
    }
  }

  public static final class ConnectedPlayer {
    final String playerId;
    final BufferedWriter out;

    ConnectedPlayer(String playerId, BufferedWriter out) {
      this.playerId = playerId;
      this.out = out;
    }
  }
}
