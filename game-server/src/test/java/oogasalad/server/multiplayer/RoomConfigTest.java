package oogasalad.server.multiplayer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RoomConfigTest {

  @Test
  void constructor_trimsRoomId_andLowercasesGameType() {
    RoomConfig cfg = new RoomConfig(" 550e8400  ", "  POKER  ", 4, Map.of());
    assertEquals("550e8400", cfg.roomId());
    assertEquals("poker", cfg.gameType());
    assertEquals(4, cfg.maxPlayers());
    assertTrue(cfg.params().isEmpty());
  }

  @Test
  void constructor_nullParams_becomesEmptyMap() {
    RoomConfig cfg = new RoomConfig("r1", "uno", 2, null);
    assertTrue(cfg.params().isEmpty());
  }

  @Test
  void constructor_paramsAreCopied() {
    Map<String, Object> in = new LinkedHashMap<>();
    in.put("smallBlind", 5);
    RoomConfig cfg = new RoomConfig("r", "poker", 2, in);
    in.put("smallBlind", 99);
    assertEquals(5, ((Number) cfg.params().get("smallBlind")).intValue());
  }

  @Test
  void constructor_nullRoomId_throws() {
    assertThrows(NullPointerException.class, () -> new RoomConfig(null, "poker", 2, Map.of()));
  }

  @Test
  void constructor_blankRoomId_throwsIllegalArgument() {
    assertThrows(IllegalArgumentException.class, () -> new RoomConfig("   ", "poker", 2, Map.of()));
  }

  @Test
  void constructor_nullGameType_throws() {
    assertThrows(NullPointerException.class, () -> new RoomConfig("room-x", null, 2, Map.of()));
  }
}
