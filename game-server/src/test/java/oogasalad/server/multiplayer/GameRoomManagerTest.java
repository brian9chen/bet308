package oogasalad.server.multiplayer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Map;
import oogasalad.model.authoring.GameDefinition;
import org.junit.jupiter.api.Test;

/**
 * Registration and definition wiring for {@link GameRoomManager}.
 *
 * @author Brian Chen
 */
class GameRoomManagerTest {

  @Test
  void hasRegisteredRoom_NullBlankOrUnknownId_ReturnsFalse() {
    GameRoomManager mgr = new GameRoomManager();
    assertFalse(mgr.hasRegisteredRoom(null));
    assertFalse(mgr.hasRegisteredRoom(""));
    assertFalse(mgr.hasRegisteredRoom("not-a-room"));
  }

  @Test
  void registerRoom_PokerRoomId_IsDiscoverableWithTrimmedId() {
    GameRoomManager mgr = new GameRoomManager();
    mgr.registerRoom(new RoomConfig("room-alpha", "poker", 4, Map.of()));
    assertTrue(mgr.hasRegisteredRoom("room-alpha"));
    assertTrue(mgr.hasRegisteredRoom("  room-alpha  "));
  }

  @Test
  void definitionForRoom_PokerWithBlindOverrides_SetsParamDefaultsFromRoom() throws IOException {
    GameRoomManager mgr = new GameRoomManager();
    RoomConfig cfg =
        new RoomConfig("room-beta", "poker", 2, Map.of("smallBlind", 7, "bigBlind", 14));
    mgr.registerRoom(cfg);
    GameDefinition def = mgr.definitionForRoom(cfg);
    assertEquals(7, def.params().get("smallBlind").defaultValue());
    assertEquals(14, def.params().get("bigBlind").defaultValue());
  }
}
