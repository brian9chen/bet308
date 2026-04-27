package oogasalad.app.gameplay;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import oogasalad.network.client.NetworkGameClient;
import oogasalad.network.protocol.ClientRuntimeStateSnapshot;

/**
 * @author Lydia Jung
 */
public final class NetworkClientGameActionModel implements GameActionModel {

  private static final Logger LOG = Logger.getLogger(NetworkClientGameActionModel.class.getName());

  private final GameState displayState;
  private final NetworkGameClient client;
  private final AtomicReference<ClientRuntimeStateSnapshot> latest =
      new AtomicReference<>(new ClientRuntimeStateSnapshot());

  public NetworkClientGameActionModel(GameState displayState, NetworkGameClient client) {
    this.displayState = Objects.requireNonNull(displayState, "displayState");
    this.client = Objects.requireNonNull(client, "client");
  }

  public void updateFromSnapshot(ClientRuntimeStateSnapshot snap) {
    latest.set(Objects.requireNonNull(snap, "snap"));
  }

  @Override
  public GameState viewState() {
    return displayState;
  }

  @Override
  public boolean isAwaitingInput() {
    return latest.get().isAwaitingInput();
  }

  @Override
  public String pendingPlayerId() {
    return latest.get().getPendingPlayerId();
  }

  @Override
  public List<String> allowedActions() {
    return latest.get().getAllowedActions();
  }

  @Override
  @SuppressWarnings("unchecked")
  public Map<String, Object> pendingActionInputs() {
    return latest.get().getPendingActionInputs();
  }

  @Override
  public void handleAction(String action, Map<String, Object> data) {
    try {
      client.sendAction(action, data);
    } catch (IOException e) {
      LOG.log(Level.WARNING, "Failed to send action to server", e);
    }
  }

  @Override
  public ExpressionEvaluator evaluator() {
    return null;
  }

  @Override
  public boolean supportsLlmAdvice() {
    return false;
  }
}
