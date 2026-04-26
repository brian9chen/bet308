package oogasalad.net;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.Random;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import oogasalad.util.ResourcePaths;
import org.junit.jupiter.api.Test;

/**
 * Snapshot apply behavior for network mirrors.
 *
 * @author Brian Chen
 */
class GameTableSnapshotTest {

  @Test
  void applySnapshotToGameState_MissingTypeJson_UsesRedactedTypeId() throws IOException {
    Path path = ResourcePaths.resolveDataPrefixPath("data/games/network/uno_network.json");
    GameDefinition def = new GameDefinitionLoader().load(path);
    GameState gs = new GameState(def, List.of("Alice", "Bob"), new Random(0));

    JsonObject snap = baseSnapshotForAliceAndBob();
    JsonArray handBob = new JsonArray();
    JsonObject card = new JsonObject();
    card.addProperty("i", "net_ci_1");
    card.add("t", JsonNull.INSTANCE);
    card.addProperty("u", false);
    handBob.add(card);
    snap.getAsJsonObject("zones").add("hand_Bob", handBob);

    GameTableSnapshot.applySnapshotToGameState(gs, snap);
    assertEquals(
        GameTableSnapshot.REDACTED_CARD_TYPE_ID,
        gs.zone("hand_Bob").cards().getFirst().cardTypeId());
  }

  @Test
  void buildForViewer_GameplaySessionSnapshot_IncludesInterpreterState() throws IOException {
    Path path = ResourcePaths.resolveDataPrefixPath("data/games/network/uno_network.json");
    GameDefinition def = new GameDefinitionLoader().load(path);
    GameState gs = new GameState(def, List.of("Alice", "Bob"), new Random(0));
    GameplaySession session = new StubSession(gs);

    JsonObject snap = GameTableSnapshot.buildForViewer(session, "Alice");

    JsonObject interp = snap.getAsJsonObject("interpreter");
    assertEquals(true, interp.get("awaitingInput").getAsBoolean());
    assertEquals("Alice", interp.get("pendingPlayerId").getAsString());
    assertEquals("playCard", interp.getAsJsonArray("allowedActions").get(0).getAsString());
  }

  private static JsonObject baseSnapshotForAliceAndBob() {
    JsonObject snap = new JsonObject();
    snap.addProperty("cardInstanceCounter", 0);
    snap.addProperty("currentPhase", "playRound");
    snap.add("activePlayerId", JsonNull.INSTANCE);

    JsonObject interp = new JsonObject();
    interp.addProperty("awaitingInput", false);
    interp.add("pendingPlayerId", JsonNull.INSTANCE);
    interp.add("allowedActions", new JsonArray());
    interp.add("pendingActionInputs", JsonNull.INSTANCE);
    snap.add("interpreter", interp);

    snap.add("variables", new JsonObject());
    snap.add("pools", new JsonObject());

    JsonObject players = new JsonObject();
    for (String pid : List.of("Alice", "Bob")) {
      JsonObject p = new JsonObject();
      p.addProperty("balance", 0);
      p.addProperty("currentBet", 0);
      p.addProperty("score", 0);
      p.addProperty("active", true);
      players.add(pid, p);
    }
    snap.add("players", players);

    snap.add("zones", new JsonObject());
    snap.add("roundResults", new JsonObject());
    snap.add("seatBettingDisplays", new JsonObject());
    return snap;
  }

  private record StubSession(GameState gameState) implements GameplaySession {

    @Override
    public ExpressionEvaluator expressionEvaluator() {
      return new ExpressionEvaluator(gameState);
    }

    @Override
    public boolean hasRenderableState() {
      return true;
    }

    @Override
    public boolean isAwaitingInput() {
      return true;
    }

    @Override
    public String pendingPlayerId() {
      return "Alice";
    }

    @Override
    public List<String> allowedActions() {
      return List.of("playCard");
    }

    @Override
    public Map<String, Object> pendingActionInputs() {
      return Map.of();
    }

    @Override
    public void handleAction(String action, Map<String, Object> data) {
      // no-op test double
    }

    @Override
    public void addStateListener(Consumer<GameState> listener) {
      // no-op test double
    }
  }
}
