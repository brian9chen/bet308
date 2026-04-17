package oogasalad.server.users;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Locale;
import java.util.Optional;
import javax.sql.DataSource;

/**
 * JDBC access to the {@code users} table. Emails are normalized to lowercase before read/write so
 * duplicate detection and lookup are case-insensitive.
 */
public final class UserRepository {

  private final DataSource ds;

  public UserRepository(DataSource ds) {
    this.ds = ds;
  }

  /**
   * Inserts a new user. Returns {@link Optional#empty()} if the email is already taken (the
   * database's unique constraint is the source of truth for duplicate detection).
   */
  public Optional<User> insert(String email, String displayName, String passwordHash) {
    String sql =
        "INSERT INTO users (email, display_name, password_hash) VALUES (?, ?, ?)";
    String normalized = normalize(email);
    try (Connection c = ds.getConnection();
        PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
      ps.setString(1, normalized);
      ps.setString(2, displayName);
      ps.setString(3, passwordHash);
      ps.executeUpdate();
      try (ResultSet keys = ps.getGeneratedKeys()) {
        if (!keys.next()) {
          throw new SQLException("No generated key returned for user insert");
        }
        long id = keys.getLong(1);
        return findById(id);
      }
    } catch (SQLException e) {
      if (isUniqueViolation(e)) {
        return Optional.empty();
      }
      throw new IllegalStateException("Failed to insert user", e);
    }
  }

  public Optional<User> findByEmail(String email) {
    return queryOne(
        "SELECT id, email, display_name, password_hash, created_at FROM users WHERE email = ?",
        normalize(email));
  }

  public Optional<User> findById(long id) {
    String sql = "SELECT id, email, display_name, password_hash, created_at FROM users WHERE id = ?";
    try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setLong(1, id);
      try (ResultSet rs = ps.executeQuery()) {
        return rs.next() ? Optional.of(map(rs)) : Optional.empty();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Failed to load user " + id, e);
    }
  }

  private Optional<User> queryOne(String sql, String stringArg) {
    try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setString(1, stringArg);
      try (ResultSet rs = ps.executeQuery()) {
        return rs.next() ? Optional.of(map(rs)) : Optional.empty();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("User lookup failed", e);
    }
  }

  private User map(ResultSet rs) throws SQLException {
    Timestamp ts = rs.getTimestamp("created_at");
    return new User(
        rs.getLong("id"),
        rs.getString("email"),
        rs.getString("display_name"),
        rs.getString("password_hash"),
        ts == null ? null : ts.toInstant());
  }

  private static boolean isUniqueViolation(SQLException e) {
    // 23505 = Postgres & H2 unique violation; check getSQLState and any cause.
    SQLException cur = e;
    while (cur != null) {
      if ("23505".equals(cur.getSQLState())) {
        return true;
      }
      cur = cur.getNextException();
    }
    return false;
  }

  private static String normalize(String email) {
    return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
  }
}
