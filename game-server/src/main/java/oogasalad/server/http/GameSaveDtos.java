package oogasalad.server.http;

import com.google.gson.JsonElement;
import java.time.Instant;
import java.util.List;
import oogasalad.server.saves.GameSave;

/**
 * Wire types for the {@code /games} endpoints. {@link SaveResponse} is reused by every handler
 * (list, create, read, update) so clients can parse a single shape regardless of which route
 * produced it.
 *
 * @author Andrew Li
 */
public final class GameSaveDtos {

  private GameSaveDtos() {
  }

  public record SaveWriteRequest(String name, Integer schemaVersion, JsonElement payload) {
  }

  public record SaveResponse(long id, long userId, String name, int schemaVersion,
                             JsonElement payload, Instant createdAt, Instant updatedAt) {

    public static SaveResponse of(GameSave save) {
      return new SaveResponse(save.id(), save.userId(), save.name(), save.schemaVersion(),
          save.payload(), save.createdAt(), save.updatedAt());
    }
  }

  public record SaveListResponse(int quota, int used, List<SaveResponse> saves) {

    public static SaveListResponse of(int quota, List<GameSave> saves) {
      return new SaveListResponse(quota, saves.size(),
          saves.stream().map(SaveResponse::of).toList());
    }
  }
}
