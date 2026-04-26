package oogasalad.server;

import java.util.Objects;
import oogasalad.env.EnvFile;

/**
 * Runtime configuration for the HTTP + DB server. Values come from environment variables with
 * local-dev-friendly defaults; never hardcode production secrets here.
 *
 * <p>Per-key JVM overrides {@code oogasalad.env.KEY} (same key name as the env variable) are read
 * first. A <em>blank</em> value means “use the built-in default for that key”,
 * so unit tests and CI are not tied to a developer {@code .env} with production URLs.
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
    String jvm = System.getProperty("oogasalad.env." + key);
    if (jvm != null) {
      return jvm.isBlank() ? fallback : jvm.trim();
    }
    String v = EnvFile.get(key);
    return (v == null || v.isBlank()) ? fallback : v;
  }
}
