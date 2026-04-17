package oogasalad.server;

import java.util.UUID;

/**
 * Test helpers: build {@link ServerConfig} instances against an in-memory H2 database so tests do
 * not require a running Postgres. H2 is configured in PostgreSQL compatibility mode so the SQL the
 * server runs works identically against either engine.
 */
public final class TestConfigs {

  private TestConfigs() {
  }

  public static ServerConfig h2(int port) {
    String jdbcUrl = "jdbc:h2:mem:oogasalad-" + UUID.randomUUID()
        + ";DB_CLOSE_DELAY=-1;MODE=PostgreSQL";
    return new ServerConfig(port, jdbcUrl, "sa", "", "org.h2.Driver");
  }

  public static ServerConfig h2RandomPort() {
    return h2(0);
  }
}
