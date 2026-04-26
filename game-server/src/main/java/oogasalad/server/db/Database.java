package oogasalad.server.db;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import javax.sql.DataSource;
import oogasalad.server.ServerConfig;

/**
 * Thin wrapper around a HikariCP pool: the rest of the server talks to {@link #dataSource()} or
 * uses {@link #healthCheck()} to confirm connectivity.
 *
 * @author Andrew Li
 */
public final class Database implements AutoCloseable {

  private final HikariDataSource ds;

  public Database(ServerConfig cfg) {
    HikariConfig hc = new HikariConfig();
    hc.setJdbcUrl(cfg.jdbcUrl());
    hc.setUsername(cfg.dbUser());
    hc.setPassword(cfg.dbPassword());
    hc.setDriverClassName(cfg.dbDriver());
    hc.setMaximumPoolSize(5);
    hc.setPoolName("oogasalad-pool");
    this.ds = new HikariDataSource(hc);
  }

  public DataSource dataSource() {
    return ds;
  }

  /**
   * Runs {@code SELECT 1} so the server can report whether the DB is reachable.
   */
  public boolean healthCheck() {
    try (Connection c = ds.getConnection();
        Statement s = c.createStatement();
        ResultSet rs = s.executeQuery("SELECT 1")) {
      return rs.next() && rs.getInt(1) == 1;
    } catch (SQLException e) {
      return false;
    }
  }

  @Override
  public void close() {
    ds.close();
  }
}
