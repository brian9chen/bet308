package oogasalad.server.http;

import io.javalin.http.Context;
import java.util.Optional;
import oogasalad.net.HttpStatus;
import oogasalad.server.http.GameSaveDtos.SaveListResponse;
import oogasalad.server.http.GameSaveDtos.SaveResponse;
import oogasalad.server.http.GameSaveDtos.SaveWriteRequest;
import oogasalad.server.saves.GameSave;
import oogasalad.server.saves.GameSaveService;
import oogasalad.server.users.User;

/**
 * HTTP handlers for cloud game saves. The controller relies on {@link AuthFilter} to authenticate
 * the caller and on {@link GameSaveService} to enforce quota / validation, so each handler stays a
 * thin translation between HTTP and service calls.
 *
 * <p>Ownership is enforced at the persistence layer (all queries are scoped by {@code user_id}),
 * which means a save belonging to another user looks identical to a non-existent one: both produce
 * {@code 404 not_found} without leaking whether the id exists.
 *
 * @author Andrew Li
 */
public final class GameSaveController {

  private final GameSaveService saves;

  public GameSaveController(GameSaveService saves) {
    this.saves = saves;
  }

  public void list(Context ctx) {
    User user = AuthFilter.currentUser(ctx);
    JsonIo.writeJson(ctx, HttpStatus.OK,
        SaveListResponse.of(GameSaveService.SAVE_QUOTA, saves.list(user.id())));
  }

  public void create(Context ctx) {
    User user = AuthFilter.currentUser(ctx);
    SaveWriteRequest req = JsonIo.readBody(ctx, SaveWriteRequest.class);
    GameSaveService.CreateResult result =
        saves.create(user.id(), req.name(), req.schemaVersion(), req.payload());
    switch (result) {
      case GameSaveService.CreateResult.Success s -> JsonIo.writeJson(
          ctx, HttpStatus.CREATED, SaveResponse.of(s.save()));
      case GameSaveService.CreateResult.InvalidInput bad -> JsonIo.writeJson(
          ctx, HttpStatus.BAD_REQUEST, ApiError.of("invalid_input", bad.message()));
      case GameSaveService.CreateResult.QuotaExceeded q -> JsonIo.writeJson(
          ctx, HttpStatus.CONFLICT, ApiError.of("quota_exceeded",
              "each account is limited to " + q.limit() + " saves"));
    }
  }

  public void get(Context ctx) {
    User user = AuthFilter.currentUser(ctx);
    long id = parseId(ctx.pathParam("id"));
    Optional<GameSave> found = saves.get(user.id(), id);
    if (found.isEmpty()) {
      writeNotFound(ctx);
      return;
    }
    JsonIo.writeJson(ctx, HttpStatus.OK, SaveResponse.of(found.get()));
  }

  public void update(Context ctx) {
    User user = AuthFilter.currentUser(ctx);
    long id = parseId(ctx.pathParam("id"));
    SaveWriteRequest req = JsonIo.readBody(ctx, SaveWriteRequest.class);
    GameSaveService.UpdateResult result =
        saves.update(user.id(), id, req.name(), req.schemaVersion(), req.payload());
    switch (result) {
      case GameSaveService.UpdateResult.Success s -> JsonIo.writeJson(
          ctx, HttpStatus.OK, SaveResponse.of(s.save()));
      case GameSaveService.UpdateResult.InvalidInput bad -> JsonIo.writeJson(
          ctx, HttpStatus.BAD_REQUEST, ApiError.of("invalid_input", bad.message()));
      case GameSaveService.UpdateResult.NotFound ignored -> writeNotFound(ctx);
    }
  }

  public void delete(Context ctx) {
    User user = AuthFilter.currentUser(ctx);
    long id = parseId(ctx.pathParam("id"));
    if (!saves.delete(user.id(), id)) {
      writeNotFound(ctx);
      return;
    }
    ctx.status(HttpStatus.NO_CONTENT);
  }

  private static long parseId(String raw) {
    try {
      return Long.parseLong(raw);
    } catch (NumberFormatException e) {
      throw new JsonIo.BadRequestException("save id must be a number");
    }
  }

  private static void writeNotFound(Context ctx) {
    JsonIo.writeJson(ctx, HttpStatus.NOT_FOUND, ApiError.of("not_found", "save does not exist"));
  }
}
