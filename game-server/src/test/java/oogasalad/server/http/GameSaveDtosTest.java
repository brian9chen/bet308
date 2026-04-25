package oogasalad.server.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.google.gson.JsonParser;
import java.time.Instant;
import java.util.List;
import oogasalad.server.saves.GameSave;
import org.junit.jupiter.api.Test;

class GameSaveDtosTest {

  @Test
  void saveResponse_of_mapsAllFieldsFromEntity() {
    var payload = JsonParser.parseString("{\"x\":1}").getAsJsonObject();
    Instant c = Instant.parse("2024-01-01T00:00:00Z");
    Instant u = Instant.parse("2024-01-02T00:00:00Z");
    GameSave save = new GameSave(10L, 3L, "MySave", 2, payload, c, u);
    GameSaveDtos.SaveResponse dto = GameSaveDtos.SaveResponse.of(save);
    assertEquals(10L, dto.id());
    assertEquals(3L, dto.userId());
    assertEquals("MySave", dto.name());
    assertEquals(2, dto.schemaVersion());
    assertSame(payload, dto.payload());
    assertEquals(c, dto.createdAt());
    assertEquals(u, dto.updatedAt());
  }

  @Test
  void saveListResponse_of_setsQuotaUsedAndMapsSaves() {
    var p = JsonParser.parseString("{}").getAsJsonObject();
    Instant now = Instant.EPOCH;
    List<GameSave> rows =
        List.of(
            new GameSave(1L, 1L, "A", 1, p, now, now),
            new GameSave(2L, 1L, "B", 1, p, now, now));
    GameSaveDtos.SaveListResponse list = GameSaveDtos.SaveListResponse.of(20, rows);
    assertEquals(20, list.quota());
    assertEquals(2, list.used());
    assertEquals(2, list.saves().size());
    assertEquals("A", list.saves().getFirst().name());
    assertEquals("B", list.saves().get(1).name());
  }
}
