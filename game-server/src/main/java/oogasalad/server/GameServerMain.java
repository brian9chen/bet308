package oogasalad.server;

import oogasalad.server.http.GameServerApp;

/**
 * Entry point for the HTTP game server. Reads configuration from environment variables (see
 * {@link ServerConfig#fromEnv()}) and serves a minimal {@code /health} endpoint backed by a real
 * JDBC connection.
 *
 * @author Andrew Li
 */
public final class GameServerMain {

  private GameServerMain() {
  }

  public static void main(String[] args) {
    ServerConfig config = ServerConfig.fromEnv();
    GameServerApp app = new GameServerApp(config).start();
    Runtime.getRuntime().addShutdownHook(new Thread(app::close, "game-server-shutdown"));
  }
}
