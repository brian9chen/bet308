package oogasalad.server.saves;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import java.util.List;
import java.util.Optional;

/**
 * Business rules around cloud saves: enforces the per-user quota and validates incoming payloads
 * before they reach the repository. The HTTP layer consumes the sealed result types below and
 * never interprets exception messages for control flow.
 *
 * <p>The quota is intentionally a small constant (see {@link #SAVE_QUOTA}) because this course
 * project runs on a free-tier Postgres instance; relaxing it later is a one-line change here.
 *
 * @author Andrew Li
 */
public final class GameSaveService {

  public static final int SAVE_QUOTA = 2;

  private static final int MAX_NAME_LEN = 200;

  public sealed interface CreateResult {
    record Success(GameSave save) implements CreateResult {}

    record InvalidInput(String message) implements CreateResult {}

    record QuotaExceeded(int limit) implements CreateResult {}
  }

  public sealed interface UpdateResult {
    record Success(GameSave save) implements UpdateResult {}

    record InvalidInput(String message) implements UpdateResult {}

    record NotFound() implements UpdateResult {}
  }

  private final GameSaveRepository saves;

  public GameSaveService(GameSaveRepository saves) {
    this.saves = saves;
  }

  public List<GameSave> list(long userId) {
    return saves.listForUser(userId);
  }

  public Optional<GameSave> get(long userId, long saveId) {
    return saves.findByIdAndUser(saveId, userId);
  }

  public CreateResult create(long userId, String name, Integer schemaVersion, JsonElement payload) {
    Optional<String> error = validate(name, schemaVersion, payload);
    if (error.isPresent()) {
      return new CreateResult.InvalidInput(error.get());
    }
    int existing = saves.countForUser(userId);
    if (existing >= SAVE_QUOTA) {
      return new CreateResult.QuotaExceeded(SAVE_QUOTA);
    }
    GameSave saved = saves.insert(userId, name.trim(), schemaVersion, payload.toString());
    return new CreateResult.Success(saved);
  }

  public UpdateResult update(
      long userId, long saveId, String name, Integer schemaVersion, JsonElement payload) {
    Optional<String> error = validate(name, schemaVersion, payload);
    if (error.isPresent()) {
      return new UpdateResult.InvalidInput(error.get());
    }
    Optional<GameSave> updated =
        saves.updateByIdAndUser(saveId, userId, name.trim(), schemaVersion, payload.toString());
    return updated
        .<UpdateResult>map(UpdateResult.Success::new)
        .orElseGet(UpdateResult.NotFound::new);
  }

  public boolean delete(long userId, long saveId) {
    return saves.deleteByIdAndUser(saveId, userId);
  }

  private static Optional<String> validate(String name, Integer schemaVersion, JsonElement payload) {
    if (name == null || name.trim().isEmpty()) {
      return Optional.of("name is required");
    }
    if (name.trim().length() > MAX_NAME_LEN) {
      return Optional.of("name is too long");
    }
    if (schemaVersion == null || schemaVersion < 1) {
      return Optional.of("schemaVersion must be a positive integer");
    }
    if (payload == null || payload instanceof JsonNull) {
      return Optional.of("payload is required");
    }
    return Optional.empty();
  }
}
