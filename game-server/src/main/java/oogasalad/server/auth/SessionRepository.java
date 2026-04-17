package oogasalad.server.auth;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import javax.sql.DataSource;

/**
 * JDBC access to the {@code sessions} table. Callers pass raw tokens; this repository hashes them
 * before any DB read or write so raw tokens never leave memory.
 */
public final class SessionRepository {

  private final DataSource ds;

  public SessionRepository(DataSource ds) {
    this.ds = ds;
  }

  public void insert(String rawToken, long userId, Instant expiresAt) {
    String sql =
        "INSERT INTO sessions (token_hash, user_id, expires_at) VALUES (?, ?, ?)";
    try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setString(1, SessionTokens.hash(rawToken));
      ps.setLong(2, userId);
      ps.setTimestamp(3, Timestamp.from(expiresAt));
      ps.executeUpdate();
    } catch (SQLException e) {
      throw new IllegalStateException("Failed to insert session", e);
    }
  }

  /**
   * Returns the session matching {@code rawToken} only if it has not yet expired.
   */
  public Optional<Session> findActive(String rawToken, Instant now) {
    String sql =
        "SELECT token_hash, user_id, created_at, expires_at FROM sessions "
            + "WHERE token_hash = ? AND expires_at > ?";
    try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setString(1, SessionTokens.hash(rawToken));
      ps.setTimestamp(2, Timestamp.from(now));
      try (ResultSet rs = ps.executeQuery()) {
        if (!rs.next()) {
          return Optional.empty();
        }
        return Optional.of(new Session(
            rs.getString("token_hash"),
            rs.getLong("user_id"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("expires_at").toInstant()));
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Failed to look up session", e);
    }
  }

  public void delete(String rawToken) {
    String sql = "DELETE FROM sessions WHERE token_hash = ?";
    try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setString(1, SessionTokens.hash(rawToken));
      ps.executeUpdate();
    } catch (SQLException e) {
      throw new IllegalStateException("Failed to delete session", e);
    }
  }
}
