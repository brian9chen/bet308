package oogasalad.server.http;

import io.javalin.Javalin;
import io.javalin.http.UnauthorizedResponse;
import oogasalad.server.ServerConfig;
import oogasalad.server.auth.AuthService;
import oogasalad.server.auth.SessionRepository;
import oogasalad.server.db.Database;
import oogasalad.server.db.Migrations;
import oogasalad.server.users.ProfileService;
import oogasalad.server.users.UserRepository;

/**
 * Application wiring: owns the {@link Database}, repositories, auth service, and Javalin HTTP
 * server. Construct, then call {@link #start()} to bind the port; {@link #close()} stops HTTP and
 * releases the pool.
 */
public final class GameServerApp implements AutoCloseable {

  private final ServerConfig config;
  private final Database db;
  private final Javalin app;

  public GameServerApp(ServerConfig config) {
    this.config = config;
    this.db = new Database(config);
    Migrations.run(db.dataSource());

    UserRepository userRepo = new UserRepository(db.dataSource());
    SessionRepository sessionRepo = new SessionRepository(db.dataSource());
    AuthService authService = new AuthService(userRepo, sessionRepo);
    ProfileService profileService = new ProfileService(userRepo);
    AuthController authController = new AuthController(authService);
    AuthFilter authFilter = new AuthFilter(authService);
    MeController meController = new MeController();
    ProfileController profileController = new ProfileController(profileService);

    this.app = Javalin.create(cfg -> {
      cfg.showJavalinBanner = false;
    });

    registerErrorHandling();

    app.get("/health", ctx -> {
      boolean dbOk = db.healthCheck();
      ctx.status(dbOk ? 200 : 503);
      ctx.contentType("application/json");
      ctx.result("{\"status\":\"" + (dbOk ? "ok" : "degraded")
          + "\",\"db\":\"" + (dbOk ? "ok" : "down") + "\"}");
    });

    app.post("/auth/register", authController::register);
    app.post("/auth/login", authController::login);

    app.before("/me", authFilter::handle);
    app.get("/me", meController::get);
    app.patch("/me", profileController::patch);
  }

  private void registerErrorHandling() {
    app.exception(JsonIo.BadRequestException.class, (e, ctx) ->
        JsonIo.writeJson(ctx, 400, ApiError.of("invalid_input", e.getMessage())));
    app.exception(UnauthorizedResponse.class, (e, ctx) ->
        JsonIo.writeJson(ctx, 401, ApiError.of("unauthorized", e.getMessage())));
    app.exception(Exception.class, (e, ctx) ->
        JsonIo.writeJson(ctx, 500, ApiError.of("internal_error", "unexpected server error")));
  }

  public GameServerApp start() {
    app.start(config.port());
    return this;
  }

  public int port() {
    return app.port();
  }

  public Database database() {
    return db;
  }

  @Override
  public void close() {
    app.stop();
    db.close();
  }
}
