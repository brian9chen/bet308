package oogasalad.server.http;

import io.javalin.http.Context;
import oogasalad.net.HttpStatus;
import oogasalad.server.auth.AuthService;
import oogasalad.server.http.AuthDtos.AuthResponse;
import oogasalad.server.http.AuthDtos.LoginRequest;
import oogasalad.server.http.AuthDtos.RegisterRequest;

/**
 * HTTP handlers for {@code /auth/register} and {@code /auth/login}. Both endpoints translate
 * {@link AuthService} sealed results into status codes; the HTTP layer stays free of business
 * logic or validation rules.
 *
 * @author Andrew Li
 */
public final class AuthController {

  private final AuthService auth;

  public AuthController(AuthService auth) {
    this.auth = auth;
  }

  public void register(Context ctx) {
    RegisterRequest req = JsonIo.readBody(ctx, RegisterRequest.class);
    AuthService.RegisterResult result =
        auth.register(req.email(), req.displayName(), req.password());
    switch (result) {
      case AuthService.RegisterResult.Success s -> JsonIo.writeJson(
          ctx, HttpStatus.CREATED, AuthResponse.of(s.user(), s.rawToken(), s.expiresAt()));
      case AuthService.RegisterResult.InvalidInput bad -> JsonIo.writeJson(
          ctx, HttpStatus.BAD_REQUEST, ApiError.of("invalid_input", bad.message()));
      case AuthService.RegisterResult.DuplicateEmail ignored -> JsonIo.writeJson(
          ctx, HttpStatus.CONFLICT, ApiError.of("duplicate_email", "an account with that email already exists"));
    }
  }

  public void login(Context ctx) {
    LoginRequest req = JsonIo.readBody(ctx, LoginRequest.class);
    AuthService.LoginResult result = auth.login(req.email(), req.password());
    switch (result) {
      case AuthService.LoginResult.Success s -> JsonIo.writeJson(
          ctx, HttpStatus.OK, AuthResponse.of(s.user(), s.rawToken(), s.expiresAt()));
      case AuthService.LoginResult.InvalidCredentials ignored -> JsonIo.writeJson(
          ctx, HttpStatus.UNAUTHORIZED, ApiError.of("invalid_credentials", "email or password is incorrect"));
    }
  }
}
