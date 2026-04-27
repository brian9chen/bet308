package oogasalad.server.http;

import io.javalin.http.Context;
import oogasalad.net.HttpStatus;
import oogasalad.server.http.AuthDtos.MeResponse;
import oogasalad.server.http.AuthDtos.ProfilePatchRequest;
import oogasalad.server.users.ProfileService;
import oogasalad.server.users.ProfileService.ProfilePatch;
import oogasalad.server.users.User;

/**
 * Handles {@code PATCH /me}. Runs after {@link AuthFilter} has authenticated the caller, so this
 * class only has to translate the JSON patch into a service call and map each sealed result to a
 * status code. The response shape matches {@code GET /me} so clients can treat either endpoint as
 * the source of truth for the current profile.
 *
 * @author Andrew Li
 */
public final class ProfileController {

  private final ProfileService profiles;

  public ProfileController(ProfileService profiles) {
    this.profiles = profiles;
  }

  public void patch(Context ctx) {
    User current = AuthFilter.currentUser(ctx);
    ProfilePatchRequest req = JsonIo.readBody(ctx, ProfilePatchRequest.class);
    ProfilePatch patch = new ProfilePatch(req.language(), req.avatarId(), req.chipBalance());

    ProfileService.UpdateResult result = profiles.update(current.id(), patch);
    switch (result) {
      case ProfileService.UpdateResult.Success s -> JsonIo.writeJson(
          ctx, HttpStatus.OK, MeResponse.of(s.user()));
      case ProfileService.UpdateResult.InvalidInput bad -> JsonIo.writeJson(
          ctx, HttpStatus.BAD_REQUEST, ApiError.of("invalid_input", bad.message()));
      case ProfileService.UpdateResult.NotFound ignored -> JsonIo.writeJson(
          ctx, HttpStatus.NOT_FOUND, ApiError.of("not_found", "user no longer exists"));
    }
  }
}
