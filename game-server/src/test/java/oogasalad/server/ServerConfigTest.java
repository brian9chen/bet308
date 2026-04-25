package oogasalad.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ServerConfigTest {

  @Test
  void fromEnv_withoutOverrides_usesDefaults() {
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

