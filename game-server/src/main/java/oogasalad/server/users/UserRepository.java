package oogasalad.server.users;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.sql.DataSource;

/**
 * JDBC access to the {@code users} table. Emails are normalized to lowercase before read/write so
 * duplicate detection and lookup are case-insensitive. Profile fields ({@code language},
 * {@code avatar_id}, {@code chip_balance}) always round-trip alongside the identity/auth columns
 * because callers treat a user and their profile as one aggregate.
 *
 * @author Andrew Li
 */
public final class UserRepository {

  private static final String SELECT_COLUMNS =
      "id, email, display_name, password_hash, created_at, language, avatar_id, chip_balance";

  private final DataSource ds;

  public UserRepository(DataSource ds) {
    this.ds = ds;
  }

  /**
   * Inserts a new user. Profile columns default at the database level, so new accounts start with
   * the catalog defaults without the server needing to restate them here. Returns
   * {@link Optional#empty()} if the email is already taken.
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
        "SELECT " + SELECT_COLUMNS + " FROM users WHERE email = ?",
        normalize(email));
  }

  public Optional<User> findById(long id) {
    String sql = "SELECT " + SELECT_COLUMNS + " FROM users WHERE id = ?";
    try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setLong(1, id);
      try (ResultSet rs = ps.executeQuery()) {
        return rs.next() ? Optional.of(map(rs)) : Optional.empty();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Failed to load user " + id, e);
    }
  }

  /**
   * Updates whichever profile fields are non-null; null arguments mean "leave this column alone"
   * so PATCH semantics are supported without extra repository methods. Returns the refreshed user
   * if the row exists, or {@link Optional#empty()} if the id is unknown. When every argument is
   * null this just re-reads the row (no UPDATE is issued).
   */
  public Optional<User> updateProfile(long id, String language, String avatarId, Long chipBalance) {
    List<String> sets = new ArrayList<>(3);
    List<Object> params = new ArrayList<>(3);
    if (language != null) {
      sets.add("language = ?");
      params.add(language);
    }
    if (avatarId != null) {
      sets.add("avatar_id = ?");
      params.add(avatarId);
    }
    if (chipBalance != null) {
      sets.add("chip_balance = ?");
      params.add(chipBalance);
    }
    if (sets.isEmpty()) {
      return findById(id);
    }

    String sql = "UPDATE users SET " + String.join(", ", sets) + " WHERE id = ?";
    try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
      for (int i = 0; i < params.size(); i++) {
        ps.setObject(i + 1, params.get(i));
      }
      ps.setLong(params.size() + 1, id);
      int updated = ps.executeUpdate();
      if (updated == 0) {
        return Optional.empty();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Failed to update profile for user " + id, e);
    }
    return findById(id);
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
        ts == null ? null : ts.toInstant(),
        rs.getString("language"),
        rs.getString("avatar_id"),
        rs.getLong("chip_balance"));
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
