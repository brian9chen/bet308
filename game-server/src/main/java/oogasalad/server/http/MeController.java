package oogasalad.server.http;

import io.javalin.http.Context;
import oogasalad.net.HttpStatus;
import oogasalad.server.http.AuthDtos.MeResponse;
import oogasalad.server.users.User;

/**
 * Returns profile info for the currently authenticated user. Relies on {@link AuthFilter} having
 * populated the current-user attribute, so this handler need not touch tokens or the DB directly.
 *
 * @author Andrew Li
 */
public final class MeController {

  public void get(Context ctx) {
    User user = AuthFilter.currentUser(ctx);
    JsonIo.writeJson(ctx, HttpStatus.OK, MeResponse.of(user));
  }
}
