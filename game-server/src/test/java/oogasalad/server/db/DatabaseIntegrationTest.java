package oogasalad.server.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import oogasalad.server.ServerConfig;
import oogasalad.server.TestConfigs;
import org.junit.jupiter.api.Test;

class DatabaseIntegrationTest {

  @Test
  void healthCheck_H2PoolFromServerConfig_Succeeds() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (Database db = new Database(cfg)) {
      assertTrue(db.healthCheck(), "SELECT 1 should succeed through the configured pool");
    }
  }

  @Test
  void migrations_freshH2_ExpectedEmptyTablesAndOrderedSchemaHistory() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (Database db = new Database(cfg)) {
      Migrations.run(db.dataSource());

      try (Connection c = db.dataSource().getConnection();
          Statement s = c.createStatement()) {
        try (ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM users")) {
          assertTrue(rs.next());
          assertEquals(0, rs.getInt(1));
        }
        try (ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM sessions")) {
          assertTrue(rs.next());
          assertEquals(0, rs.getInt(1));
        }
        try (ResultSet rs = s.executeQuery(
            "SELECT language, avatar_id, chip_balance FROM users WHERE 1 = 0")) {
          // The query only needs to parse, proving the V003 profile columns exist.
          assertEquals(3, rs.getMetaData().getColumnCount(),
              "V003 should add language, avatar_id, and chip_balance to users");
        }
        try (ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM game_saves")) {
          assertTrue(rs.next());
          assertEquals(0, rs.getInt(1),
              "V004 should create an empty game_saves table");
        }
        try (ResultSet rs =
            s.executeQuery("SELECT version, script FROM schema_history ORDER BY version")) {
          assertTrue(rs.next(), "schema_history should record at least one applied migration");
          assertEquals(1, rs.getInt(1));
          assertEquals("V001__init_users.sql", rs.getString(2));
          assertTrue(rs.next(), "schema_history should record V002");
          assertEquals(2, rs.getInt(1));
          assertEquals("V002__auth.sql", rs.getString(2));
          assertTrue(rs.next(), "schema_history should record V003");
          assertEquals(3, rs.getInt(1));
          assertEquals("V003__profile_fields.sql", rs.getString(2));
          assertTrue(rs.next(), "schema_history should record V004");
          assertEquals(4, rs.getInt(1));
          assertEquals("V004__game_saves.sql", rs.getString(2));
          assertTrue(rs.next(), "schema_history should record V005");
          assertEquals(5, rs.getInt(1));
          assertEquals("V005__starter_chips.sql", rs.getString(2));
        }
      }
    }
  }

  @Test
  void migrations_runTwice_DoesNotDuplicateSchemaHistory() throws Exception {
    ServerConfig cfg = TestConfigs.h2RandomPort();
    try (Database db = new Database(cfg)) {
      Migrations.run(db.dataSource());
      int firstCount = historyCount(db);
      Migrations.run(db.dataSource());
      int secondCount = historyCount(db);

      assertEquals(firstCount, secondCount,
          "running migrations twice should not duplicate history rows");
    }
  }

  private static int historyCount(Database db) throws Exception {
    try (Connection c = db.dataSource().getConnection();
        Statement s = c.createStatement();
        ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM schema_history")) {
      assertTrue(rs.next());
      return rs.getInt(1);
    }
  }
}
