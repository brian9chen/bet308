package oogasalad.server.http;

import io.javalin.Javalin;
import oogasalad.server.ServerConfig;
import oogasalad.server.db.Database;
import oogasalad.server.db.Migrations;

/**
 * Application wiring: owns the {@link Database} and the Javalin HTTP server. Construct, then call
 * {@link #start()} to bind the port; {@link #close()} stops HTTP and releases the pool.
 */
public final class GameServerApp implements AutoCloseable {

  private final ServerConfig config;
  private final Database db;
  private final Javalin app;

  public GameServerApp(ServerConfig config) {
    this.config = config;
    this.db = new Database(config);
    Migrations.run(db.dataSource());
    this.app = Javalin.create(cfg -> {
      cfg.showJavalinBanner = false;
    }).get("/health", ctx -> {
      boolean dbOk = db.healthCheck();
      ctx.status(dbOk ? 200 : 503);
      ctx.contentType("application/json");
      ctx.result("{\"status\":\"" + (dbOk ? "ok" : "degraded")
          + "\",\"db\":\"" + (dbOk ? "ok" : "down") + "\"}");
    });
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
