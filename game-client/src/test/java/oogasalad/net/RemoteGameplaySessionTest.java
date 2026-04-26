package oogasalad.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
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
  void throwableMessageOrFallbackWhenAbsent_NullMessage_ReturnsFallback() {
    assertEquals(
        "parse_error",
        RemoteGameplaySession.throwableMessageOrFallbackWhenAbsent(
            new RuntimeException(), "parse_error"));
  }

  @Test
  void throwableMessageOrFallbackWhenAbsent_NonNullMessage_ReturnsThatMessage() {
    assertEquals(
        "boom",
        RemoteGameplaySession.throwableMessageOrFallbackWhenAbsent(
            new RuntimeException("boom"), "ignored"));
  }

  @Test
  void receiveJoined_PayloadWithGameType_SetsGameTypeAndLocalPlayerId() throws IOException {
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
  void receiveJoined_PayloadWithoutGameType_RecordsMissingGameTypeError() throws IOException {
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
  void receiveLobby_PayloadWithCounts_DeliversToRegisteredListener() throws IOException {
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
  void receiveRoomClosed_ReasonInPayload_ForwardsReasonToErrorHandler() throws IOException {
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
  void receiveGameStarted_AfterJoinMessage_BuildsRenderableStateWithPlayerOrder() throws IOException {
    GameDefinition def = NetworkGameDefinitions.load("poker");
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            def, URI.create("ws://unused"), null, "Eve", "poker", m -> {}, Runnable::run);
    assertFalse(session.hasRenderableState());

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

  @Test
  void gameTypeHintWhenNull_DefaultsToPoker() throws IOException {
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            null, URI.create("ws://unused"), null, "Name", null, m -> {}, Runnable::run);
    assertEquals("poker", session.gameType());
  }

  @Test
  void receiveJoined_WithoutPreloadedDefinition_LoadsFromNetwork() throws IOException {
    List<String> errors = new CopyOnWriteArrayList<>();
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            null, URI.create("ws://unused"), null, "Glen", "poker", errors::add, Runnable::run);

    JsonObject joined = new JsonObject();
    joined.addProperty("type", GameWire.JOINED);
    joined.addProperty("gameType", "poker");
    joined.addProperty("playerId", "Glen_0");
    joined.addProperty("roomId", "room-1");
    joined.addProperty("maxPlayers", 2);
    session.deliverTestMessage(joined.toString());

    assertTrue(errors.isEmpty(), errors::toString);
    assertEquals("poker", session.gameType());
    assertEquals("Glen_0", session.localPlayerId());
  }

  @Test
  void receiveError_WithCode_ForwardsToHandler() throws IOException {
    GameDefinition def = NetworkGameDefinitions.load("poker");
    List<String> errors = new CopyOnWriteArrayList<>();
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            def, URI.create("ws://unused"), null, "Hal", "poker", errors::add, Runnable::run);

    JsonObject err = new JsonObject();
    err.addProperty("type", GameWire.ERROR);
    err.addProperty("code", "turn_timeout");
    session.deliverTestMessage(err.toString());

    assertEquals("turn_timeout", errors.getFirst());
  }

  @Test
  void receiveError_WithoutCode_UsesErrorDefault() throws IOException {
    GameDefinition def = NetworkGameDefinitions.load("poker");
    List<String> errors = new CopyOnWriteArrayList<>();
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            def, URI.create("ws://unused"), null, "Iris", "poker", errors::add, Runnable::run);

    JsonObject err = new JsonObject();
    err.addProperty("type", GameWire.ERROR);
    session.deliverTestMessage(err.toString());

    assertEquals("error", errors.getFirst());
  }

  @Test
  void gameStarted_WithoutDefinition_RecordsDefinitionNotReady() throws IOException {
    List<String> errors = new CopyOnWriteArrayList<>();
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            null, URI.create("ws://unused"), null, "Jay", "poker", errors::add, Runnable::run);

    JsonObject started = new JsonObject();
    started.addProperty("type", GameWire.GAME_STARTED);
    JsonArray order = new JsonArray();
    order.add("Jay_0");
    started.add("playerOrder", order);
    session.deliverTestMessage(started.toString());

    assertEquals("definition_not_ready", errors.getFirst());
  }

  @Test
  void deliverTestMessage_InvalidJson_ProducesErrorMessage() throws IOException {
    GameDefinition def = NetworkGameDefinitions.load("poker");
    List<String> errors = new CopyOnWriteArrayList<>();
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            def, URI.create("ws://unused"), null, "Kim", "poker", errors::add, Runnable::run);
    session.deliverTestMessage("not valid json {");
    assertTrue(errors.getFirst() != null && !errors.getFirst().isEmpty());
  }

  @Test
  void receiveSnapshot_BeforeGameStarted_DoesNotCrash() throws IOException {
    GameDefinition def = NetworkGameDefinitions.load("poker");
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            def, URI.create("ws://unused"), null, "Lou", "poker", m -> {}, Runnable::run);
    JsonObject snap = new JsonObject();
    snap.addProperty("type", GameWire.SNAPSHOT);
    session.deliverTestMessage(snap.toString());
  }

  @Test
  void addStateListener_RejectsNull() throws IOException {
    GameDefinition def = NetworkGameDefinitions.load("poker");
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            def, URI.create("ws://unused"), null, "Mo", "poker", m -> {}, Runnable::run);
    assertThrows(NullPointerException.class, () -> session.addStateListener(null));
  }

  @Test
  void addLobbyListener_RejectsNull() throws IOException {
    GameDefinition def = NetworkGameDefinitions.load("poker");
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            def, URI.create("ws://unused"), null, "Pat", "poker", m -> {}, Runnable::run);
    assertThrows(NullPointerException.class, () -> session.addLobbyListener(null));
  }

  @Test
  void receiveLobby_UsesUiRunnerForDispatch() throws IOException {
    GameDefinition def = NetworkGameDefinitions.load("poker");
    List<Runnable> scheduledTasks = new ArrayList<>();
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            def, URI.create("ws://unused"), null, "Ray", "poker", m -> {}, scheduledTasks::add);

    AtomicReference<JsonObject> received = new AtomicReference<>();
    session.addLobbyListener(received::set);

    JsonObject lobby = new JsonObject();
    lobby.addProperty("type", GameWire.LOBBY);
    lobby.addProperty("roomId", "r1");
    lobby.addProperty("currentPlayers", 2);
    session.deliverTestMessage(lobby.toString());

    assertEquals(1, scheduledTasks.size());
    assertNull(received.get());
    scheduledTasks.getFirst().run();
    assertEquals(2, received.get().get("currentPlayers").getAsInt());
  }

  @Test
  void notifyListeners_UsesUiRunnerForDispatch() throws Exception {
    GameDefinition def = NetworkGameDefinitions.load("poker");
    List<Runnable> scheduledTasks = new ArrayList<>();
    RemoteGameplaySession session =
        new RemoteGameplaySession(
            def, URI.create("ws://unused"), null, "Sam", "poker", m -> {}, scheduledTasks::add);

    AtomicReference<Integer> playerCount = new AtomicReference<>();
    session.addStateListener(state -> playerCount.set(state.players().size()));

    JsonObject started = new JsonObject();
    started.addProperty("type", GameWire.GAME_STARTED);
    JsonArray order = new JsonArray();
    order.add("Sam_0");
    order.add("Tia_1");
    started.add("playerOrder", order);
    session.deliverTestMessage(started.toString());

    var notifyMethod = RemoteGameplaySession.class.getDeclaredMethod("notifyListeners");
    notifyMethod.setAccessible(true);
    notifyMethod.invoke(session);

    assertEquals(1, scheduledTasks.size());
    assertNull(playerCount.get());
    scheduledTasks.getFirst().run();
    assertEquals(2, playerCount.get());
  }
}
