package oogasalad.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import oogasalad.model.authoring.GameDefinition;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for inbound message handling (no live WebSocket, no JavaFX thread).
 *
 * @author Brian Chen
 */
class RemoteGameplaySessionTest {

  @Test
  void receiveJoined_PayloadWithGameType_setsGameTypeAndLocalPlayerId() throws IOException {
    GameDefinition def = NetworkGameDefinitions.load("poker");
    List<String> errors = new CopyOnWriteArrayList<>();
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            def, URI.create("ws://unused"), null, "Alice", "poker", errors::add, Runnable::run);

    JsonObject joined = new JsonObject();
    joined.addProperty("type", GameWire.JOINED);
    joined.addProperty("gameType", "poker");
    joined.addProperty("playerId", "Alice_0");
    joined.addProperty("roomId", "room-x");
    joined.addProperty("maxPlayers", 2);
    session.deliverTestMessage(joined.toString());

    assertTrue(errors.isEmpty(), errors::toString);
    assertEquals("poker", session.gameType());
    assertEquals("Alice_0", session.localPlayerId());
  }

  @Test
  void receiveJoined_PayloadWithoutGameType_recordsMissingGameTypeError() throws IOException {
    GameDefinition def = NetworkGameDefinitions.load("poker");
    List<String> errors = new CopyOnWriteArrayList<>();
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            def, URI.create("ws://unused"), null, "Bob", "poker", errors::add, Runnable::run);

    JsonObject joined = new JsonObject();
    joined.addProperty("type", GameWire.JOINED);
    joined.addProperty("playerId", "Bob_0");
    session.deliverTestMessage(joined.toString());

    assertEquals("missing_gameType", errors.getFirst());
  }

  @Test
  void receiveLobby_PayloadWithCounts_deliversToRegisteredListener() throws IOException {
    GameDefinition def = NetworkGameDefinitions.load("poker");
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            def, URI.create("ws://unused"), null, "Carl", "poker", m -> {}, Runnable::run);

    AtomicReference<JsonObject> received = new AtomicReference<>();
    session.addLobbyListener(received::set);

    JsonObject lobby = new JsonObject();
    lobby.addProperty("type", GameWire.LOBBY);
    lobby.addProperty("roomId", "r1");
    lobby.addProperty("gameType", "poker");
    lobby.addProperty("maxPlayers", 4);
    lobby.addProperty("currentPlayers", 2);
    session.deliverTestMessage(lobby.toString());

    assertEquals(2, received.get().get("currentPlayers").getAsInt());
    assertEquals(4, received.get().get("maxPlayers").getAsInt());
  }

  @Test
  void receiveRoomClosed_ReasonInPayload_forwardsReasonToErrorHandler() throws IOException {
    GameDefinition def = NetworkGameDefinitions.load("poker");
    List<String> errors = new CopyOnWriteArrayList<>();
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            def, URI.create("ws://unused"), null, "Dana", "poker", errors::add, Runnable::run);

    JsonObject closed = new JsonObject();
    closed.addProperty("type", GameWire.ROOM_CLOSED);
    closed.addProperty("reason", "player_left");
    session.deliverTestMessage(closed.toString());

    assertEquals("player_left", errors.getFirst());
  }

  @Test
  void receiveGameStarted_AfterJoinMessage_buildsRenderableStateWithPlayerOrder() throws IOException {
    GameDefinition def = NetworkGameDefinitions.load("poker");
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            def, URI.create("ws://unused"), null, "Eve", "poker", m -> {}, Runnable::run);

    JsonObject joined = new JsonObject();
    joined.addProperty("type", GameWire.JOINED);
    joined.addProperty("gameType", "poker");
    joined.addProperty("playerId", "Eve_0");
    joined.addProperty("roomId", "r");
    joined.addProperty("maxPlayers", 2);
    session.deliverTestMessage(joined.toString());

    JsonObject started = new JsonObject();
    started.addProperty("type", GameWire.GAME_STARTED);
    JsonArray order = new JsonArray();
    order.add("Eve_0");
    order.add("Frank_1");
    started.add("playerOrder", order);
    session.deliverTestMessage(started.toString());

    assertTrue(session.hasRenderableState());
    assertEquals(2, session.gameState().players().size());
  }
}
