package oogasalad.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ServerConfigTest {

  private static final String JVM_PREFIX = "oogasalad.env.";

  @AfterEach
  void clearJvmEnvOverrides() {
    System.clearProperty(JVM_PREFIX + "PORT");
    System.clearProperty(JVM_PREFIX + "DB_URL");
    System.clearProperty(JVM_PREFIX + "DB_USER");
    System.clearProperty(JVM_PREFIX + "DB_PASSWORD");
    System.clearProperty(JVM_PREFIX + "DB_DRIVER");
  }

  @Test
  void fromEnv_withoutOverrides_usesDefaults() {
    // Blank JVM entries ignore .env / process environment (e.g. production DB from repo .env).
    System.setProperty(JVM_PREFIX + "PORT", "");
    System.setProperty(JVM_PREFIX + "DB_URL", "");
    System.setProperty(JVM_PREFIX + "DB_USER", "");
    System.setProperty(JVM_PREFIX + "DB_PASSWORD", "");
    System.setProperty(JVM_PREFIX + "DB_DRIVER", "");
    ServerConfig cfg = ServerConfig.fromEnv();
    assertEquals(7070, cfg.port());
    assertEquals("jdbc:postgresql://localhost:5432/oogasalad", cfg.jdbcUrl());
    assertEquals("oogasalad", cfg.dbUser());
    assertEquals("oogasalad", cfg.dbPassword());
    assertEquals("org.postgresql.Driver", cfg.dbDriver());
  }

  @Test
  void constructor_portOutOfRange_throws() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new ServerConfig(-1, "jdbc:x", "u", "p", "d"));
    assertThrows(
        IllegalArgumentException.class,
        () -> new ServerConfig(70000, "jdbc:x", "u", "p", "d"));
  }
}

