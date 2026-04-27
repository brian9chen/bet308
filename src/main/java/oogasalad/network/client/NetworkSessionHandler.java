package oogasalad.network.client;

import oogasalad.network.protocol.ClientRuntimeStateSnapshot;
import oogasalad.network.protocol.LobbySnapshot;

/**
 * @author Lydia Jung
 */
public interface NetworkSessionHandler {

  void onLobbyJoined(LobbySnapshot lobby, String yourPlayerId);

  void onLobbyUpdate(LobbySnapshot lobby);

  void onGameStarted(JoinedPayload payload);

  void onState(ClientRuntimeStateSnapshot snap);

  void onError(String message);
}
