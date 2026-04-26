package oogasalad.server;

import java.util.Objects;
import oogasalad.env.EnvFile;

/**
 * Runtime configuration for the HTTP + DB server. Values come from environment variables with
 * local-dev-friendly defaults; never hardcode production secrets here.
 *
 * @author Andrew Li
 */
public record ServerConfig(
    int port,
    String jdbcUrl,
    String dbUser,
    String dbPassword,
    String dbDriver) {

  public ServerConfig {
    Objects.requireNonNull(jdbcUrl, "jdbcUrl");
    Objects.requireNonNull(dbUser, "dbUser");
    Objects.requireNonNull(dbPassword, "dbPassword");
    Objects.requireNonNull(dbDriver, "dbDriver");
    if (port < 0 || port > 65535) {
      throw new IllegalArgumentException("port out of range: " + port);
    }
  }

  public static ServerConfig fromEnv() {
    return new ServerConfig(
        Integer.parseInt(envOrDefault("PORT", "7070")),
        envOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/oogasalad"),
        envOrDefault("DB_USER", "oogasalad"),
        envOrDefault("DB_PASSWORD", "oogasalad"),
        envOrDefault("DB_DRIVER", "org.postgresql.Driver"));
  }

  private static String envOrDefault(String key, String fallback) {
    String v = EnvFile.get(key);
    return (v == null || v.isBlank()) ? fallback : v;
  }
}
