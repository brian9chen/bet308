package oogasalad.server.saves;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;

/**
 * JDBC access to {@code game_saves}. Every read/write is scoped by {@code (id, user_id)} so the
 * database is the authority on ownership; calling code never has to remember to add a
 * {@code WHERE user_id = ?} clause and we cannot accidentally leak another account's saves.
 *
 * @author Andrew Li
 */
public final class GameSaveRepository {

  private static final String COLUMNS =
      "id, user_id, name, schema_version, payload, created_at, updated_at";

  private final DataSource ds;

  public GameSaveRepository(DataSource ds) {
    this.ds = ds;
  }

  public int countForUser(long userId) {
    String sql = "SELECT COUNT(*) FROM game_saves WHERE user_id = ?";
    try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setLong(1, userId);
      try (ResultSet rs = ps.executeQuery()) {
        return rs.next() ? rs.getInt(1) : 0;
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Failed to count saves for user " + userId, e);
    }
  }

  public List<GameSave> listForUser(long userId) {
    String sql =
        "SELECT " + COLUMNS + " FROM game_saves WHERE user_id = ? ORDER BY created_at ASC, id ASC";
    List<GameSave> out = new ArrayList<>();
    try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setLong(1, userId);
      try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
          out.add(map(rs));
        }
      }
      return out;
    } catch (SQLException e) {
      throw new IllegalStateException("Failed to list saves for user " + userId, e);
    }
  }

  public GameSave insert(long userId, String name, int schemaVersion, String payloadJson) {
    String sql =
        "INSERT INTO game_saves (user_id, name, schema_version, payload) VALUES (?, ?, ?, ?)";
    try (Connection c = ds.getConnection();
        PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
      ps.setLong(1, userId);
      ps.setString(2, name);
      ps.setInt(3, schemaVersion);
      ps.setString(4, payloadJson);
      ps.executeUpdate();
      try (ResultSet keys = ps.getGeneratedKeys()) {
        if (!keys.next()) {
          throw new SQLException("No generated key returned for game save insert");
        }
        long id = keys.getLong(1);
        return findByIdAndUser(id, userId).orElseThrow(
            () -> new IllegalStateException("Newly inserted save disappeared: " + id));
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Failed to insert save for user " + userId, e);
    }
  }

  public Optional<GameSave> findByIdAndUser(long id, long userId) {
    String sql = "SELECT " + COLUMNS + " FROM game_saves WHERE id = ? AND user_id = ?";
    try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setLong(1, id);
      ps.setLong(2, userId);
      try (ResultSet rs = ps.executeQuery()) {
        return rs.next() ? Optional.of(map(rs)) : Optional.empty();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Failed to load save " + id, e);
    }
  }

  public Optional<GameSave> updateByIdAndUser(
      long id, long userId, String name, int schemaVersion, String payloadJson) {
    String sql = "UPDATE game_saves "
        + "SET name = ?, schema_version = ?, payload = ?, updated_at = CURRENT_TIMESTAMP "
        + "WHERE id = ? AND user_id = ?";
    try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setString(1, name);
      ps.setInt(2, schemaVersion);
      ps.setString(3, payloadJson);
      ps.setLong(4, id);
      ps.setLong(5, userId);
      int updated = ps.executeUpdate();
      if (updated == 0) {
        return Optional.empty();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Failed to update save " + id, e);
    }
    return findByIdAndUser(id, userId);
  }

  public boolean deleteByIdAndUser(long id, long userId) {
    String sql = "DELETE FROM game_saves WHERE id = ? AND user_id = ?";
    try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
      ps.setLong(1, id);
      ps.setLong(2, userId);
      return ps.executeUpdate() > 0;
    } catch (SQLException e) {
      throw new IllegalStateException("Failed to delete save " + id, e);
    }
  }

  private GameSave map(ResultSet rs) throws SQLException {
    String payloadJson = rs.getString("payload");
    JsonElement payload = JsonParser.parseString(payloadJson);
    Timestamp created = rs.getTimestamp("created_at");
    Timestamp updated = rs.getTimestamp("updated_at");
    return new GameSave(
        rs.getLong("id"),
        rs.getLong("user_id"),
        rs.getString("name"),
        rs.getInt("schema_version"),
        payload,
        created == null ? null : created.toInstant(),
        updated == null ? null : updated.toInstant());
  }
}
