package oogasalad.server.db;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.stream.Collectors;
import javax.sql.DataSource;

/**
 * Minimal migration runner: executes classpath scripts in order and records applied versions in
 * {@code schema_history}. Keeping this hand-rolled avoids pulling in Flyway for a course project.
 *
 * <p>To add a migration, drop a new file under {@code /db/migrations/} and append its script name
 * to {@link #SCRIPTS} in the intended order.
 *
 * @author Andrew Li
 */
public final class Migrations {

  private static final String MIGRATIONS_DIR = "/db/migrations/";

  private static final List<String> SCRIPTS = List.of(
      "V001__init_users.sql",
      "V002__auth.sql",
      "V003__profile_fields.sql",
      "V004__game_saves.sql",
      "V005__starter_chips.sql"
  );

  private Migrations() {
  }

  public static void run(DataSource ds) {
    try (Connection c = ds.getConnection()) {
      c.setAutoCommit(false);
      ensureHistoryTable(c);
      for (String script : SCRIPTS) {
        int version = parseVersion(script);
        if (isApplied(c, version)) {
          continue;
        }
        String sql = readResource(MIGRATIONS_DIR + script);
        execute(c, sql);
        recordApplied(c, version, script);
        c.commit();
      }
    } catch (SQLException | IOException e) {
      throw new IllegalStateException("Migration failed", e);
    }
  }

  private static void ensureHistoryTable(Connection c) throws SQLException {
    try (Statement s = c.createStatement()) {
      s.execute(
          "CREATE TABLE IF NOT EXISTS schema_history ("
              + "version INT PRIMARY KEY,"
              + "script VARCHAR(200) NOT NULL,"
              + "applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP)");
    }
    c.commit();
  }

  private static boolean isApplied(Connection c, int version) throws SQLException {
    try (PreparedStatement ps =
        c.prepareStatement("SELECT 1 FROM schema_history WHERE version = ?")) {
      ps.setInt(1, version);
      try (ResultSet rs = ps.executeQuery()) {
        return rs.next();
      }
    }
  }

  private static void recordApplied(Connection c, int version, String script) throws SQLException {
    try (PreparedStatement ps =
        c.prepareStatement("INSERT INTO schema_history (version, script) VALUES (?, ?)")) {
      ps.setInt(1, version);
      ps.setString(2, script);
      ps.executeUpdate();
    }
  }

  private static void execute(Connection c, String sql) throws SQLException {
    try (Statement s = c.createStatement()) {
      for (String stmt : splitStatements(sql)) {
        if (!stmt.isBlank()) {
          s.execute(stmt);
        }
      }
    }
  }

  private static List<String> splitStatements(String sql) {
    return List.of(sql.split(";\\s*(\\r?\\n|$)"));
  }

  private static int parseVersion(String script) {
    // scripts look like V001__init.sql
    int vEnd = script.indexOf("__");
    if (!script.startsWith("V") || vEnd <= 1) {
      throw new IllegalArgumentException("Bad migration name: " + script);
    }
    return Integer.parseInt(script.substring(1, vEnd));
  }

  private static String readResource(String resourcePath) throws IOException {
    try (InputStream in = Migrations.class.getResourceAsStream(resourcePath)) {
      if (in == null) {
        throw new IOException("Missing migration resource: " + resourcePath);
      }
      try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
        return r.lines().collect(Collectors.joining("\n"));
      }
    }
  }
}
