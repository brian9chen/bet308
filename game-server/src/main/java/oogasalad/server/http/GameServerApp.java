package oogasalad.server.http;

import io.javalin.Javalin;
import io.javalin.http.UnauthorizedResponse;
import io.javalin.websocket.WsConfig;
import java.util.function.Consumer;
import java.nio.file.Files;
import java.nio.file.Path;
import oogasalad.net.HttpStatus;
import oogasalad.server.ServerConfig;
import oogasalad.env.EnvFile;
import oogasalad.model.ai.llm.LLMClient;
import oogasalad.model.ai.llm.OpenAIClient;
import oogasalad.server.multiplayer.GameRoomManager;
import oogasalad.util.ResourcePaths;
import oogasalad.server.auth.AuthService;
import oogasalad.server.auth.SessionRepository;
import oogasalad.server.db.Database;
import oogasalad.server.db.Migrations;
import oogasalad.server.saves.GameSaveRepository;
import oogasalad.server.saves.GameSaveService;
import oogasalad.server.users.ProfileService;
import oogasalad.server.users.UserRepository;

/**
 * Application wiring: owns the {@link Database}, repositories, auth service, Javalin HTTP server,
 * and multiplayer routes ({@code POST /rooms}, {@code /ws/game/{roomId}}).
 *
 * <p>Construct, then call {@link #start()} to bind the port; {@link #close()} stops HTTP and
 * releases the pool.
 *
 * @author Brian Chen
 * @author Andrew Li
 */
public final class GameServerApp implements AutoCloseable {

  private final ServerConfig config;
  private final Database db;
  private final Javalin app;

  public GameServerApp(ServerConfig config) {
    configureBundledGameData();
    this.config = config;
    this.db = new Database(config);
    Migrations.run(db.dataSource());

    UserRepository userRepo = new UserRepository(db.dataSource());
    SessionRepository sessionRepo = new SessionRepository(db.dataSource());
    GameSaveRepository saveRepo = new GameSaveRepository(db.dataSource());
    AuthService authService = new AuthService(userRepo, sessionRepo);
    ProfileService profileService = new ProfileService(userRepo);
    GameSaveService gameSaveService = new GameSaveService(saveRepo);
    AuthController authController = new AuthController(authService);
    AuthFilter authFilter = new AuthFilter(authService);
    MeController meController = new MeController();
    ProfileController profileController = new ProfileController(profileService);
    GameSaveController gameSaveController = new GameSaveController(gameSaveService);
    GameRoomManager gameRoomManager = new GameRoomManager(createLlmClient());
    RoomController roomController = new RoomController(gameRoomManager);

    this.app = Javalin.create(cfg -> {
      cfg.showJavalinBanner = false;
    });

    registerErrorHandling();

    app.get("/health", ctx -> {
      boolean dbOk = db.healthCheck();
      ctx.status(dbOk ? HttpStatus.OK : HttpStatus.UNAVAILABLE);
      ctx.contentType("application/json");
      ctx.result("{\"status\":\"" + (dbOk ? "ok" : "degraded")
          + "\",\"db\":\"" + (dbOk ? "ok" : "down") + "\"}");
    });

    app.post("/auth/register", authController::register);
    app.post("/auth/login", authController::login);

    app.before("/me", authFilter::handle);
    app.get("/me", meController::get);
    app.patch("/me", profileController::patch);

    // Authenticate /games and /games/{id}; before() is path-exact, so both entries are needed.
    app.before("/games", authFilter::handle);
    app.before("/games/*", authFilter::handle);
    app.get("/games", gameSaveController::list);
    app.post("/games", gameSaveController::create);
    app.get("/games/{id}", gameSaveController::get);
    app.put("/games/{id}", gameSaveController::update);
    app.delete("/games/{id}", gameSaveController::delete);

    app.post("/rooms", roomController::createRoom);
    app.post("/poker/rooms", roomController::createRoom);

    Consumer<WsConfig> multiplayerWs = ws -> {
      ws.onConnect(ctx -> {});
      ws.onMessage(ctx ->
          gameRoomManager.onMessage(ctx, ctx.pathParam("roomId"), ctx.message()));
      ws.onClose(ctx -> gameRoomManager.onClose(ctx, ctx.pathParam("roomId")));
    };
    app.ws("/ws/game/{roomId}", multiplayerWs);
    app.ws("/ws/poker/{roomId}", multiplayerWs);
  }

  private static void configureBundledGameData() {
    String env = EnvFile.get("OOGASALAD_DATA_ROOT");
    if (env != null && !env.isBlank()) {
      ResourcePaths.setDataRootOverride(Path.of(env.trim()));
      return;
    }
    Path cwd = Path.of("").toAbsolutePath().normalize();
    Path nested = cwd.resolve("game-client").resolve("data");
    if (Files.isDirectory(nested.resolve("games"))) {
      ResourcePaths.setDataRootOverride(nested);
      return;
    }
    Path flat = cwd.resolve("data");
    if (Files.isDirectory(flat.resolve("games"))) {
      ResourcePaths.setDataRootOverride(flat);
    }
  }

  private static LLMClient createLlmClient() {
    if (!EnvFile.isPresent("API_KEY")) {
      return null;
    }
    return new OpenAIClient(EnvFile.get("API_KEY"));
  }

  private void registerErrorHandling() {
    app.exception(JsonIo.BadRequestException.class, (e, ctx) ->
        JsonIo.writeJson(ctx, HttpStatus.BAD_REQUEST, ApiError.of("invalid_input", e.getMessage())));
    app.exception(UnauthorizedResponse.class, (e, ctx) ->
        JsonIo.writeJson(ctx, HttpStatus.UNAUTHORIZED, ApiError.of("unauthorized", e.getMessage())));
    app.exception(Exception.class, (e, ctx) ->
        JsonIo.writeJson(ctx, HttpStatus.INTERNAL_ERROR, ApiError.of("internal_error", "unexpected server error")));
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
