package oogasalad.app;

import java.io.IOException;
import java.net.URI;
import java.util.Locale;
import java.util.function.Consumer;
import javafx.application.Platform;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.net.ClientSettings;
import oogasalad.net.GameServerClient;
import oogasalad.net.GameWire;
import oogasalad.net.NetworkGameDefinitions;
import oogasalad.net.RemoteGameplaySession;

/**
 * Multiplayer connection and disconnect flow helper.
 *
 * @author Lydia Jung
 */
public class MultiplayerFlowCoordinator {

  public RemoteGameplaySession buildRemoteSession(
      String roomId,
      String displayName,
      String token,
      String websocketBaseUrl,
      GameServerClient.CreateRoomResponse meta,
      Consumer<String> onDisconnect)
      throws IOException {
    GameDefinition preloaded = null;
    String gameTypeHint = "poker";
    if (meta != null) {
      gameTypeHint = meta.gameType();
      preloaded = NetworkGameDefinitions.load(meta.gameType());
    }
    URI wsUri = buildRoomWebSocketUri(websocketBaseUrl, roomId);
    return new RemoteGameplaySession(
        preloaded,
        wsUri,
        token,
        displayName,
        gameTypeHint,
        msg -> Platform.runLater(() -> onDisconnect.accept(msg)),
        Platform::runLater);
  }

  public RemoteGameplaySession buildRemoteSession(
      String roomId,
      String displayName,
      String token,
      GameServerClient.CreateRoomResponse meta,
      Consumer<String> onDisconnect)
      throws IOException {
    return buildRemoteSession(
        roomId,
        displayName,
        token,
        ClientSettings.serverWebSocketBaseUrl(),
        meta,
        onDisconnect);
  }

  public boolean shouldTreatAsRoomEndedByPeer(String code) {
    String normalized = code == null ? "" : code.trim().toLowerCase(Locale.ROOT);
    return "player_left".equals(normalized)
        || GameWire.ROOM_CLOSED.equals(normalized)
        || normalized.contains("room_closed");
  }

  static URI buildRoomWebSocketUri(String websocketBaseUrl, String roomId) {
    return URI.create(websocketBaseUrl + "/ws/game/" + roomId);
  }
}
