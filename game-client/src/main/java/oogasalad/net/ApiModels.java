package oogasalad.net;

import com.google.gson.JsonElement;
import java.time.Instant;
import java.util.List;

/**
 * Gson-friendly DTOs mirroring the game-server JSON wire format for auth, profile, and cloud
 * saves.
 *
 * @author Andrew Li
 */
public final class ApiModels {

  private ApiModels() {
  }

  public record AuthResponse(long userId, String email, String displayName, String token,
                             Instant expiresAt) {
  }

  public record RegisterRequest(String email, String displayName, String password) {
  }

  public record LoginRequest(String email, String password) {
  }

  public record MeResponse(long userId, String email, String displayName,
                           String language, String avatarId, long chipBalance) {
  }

  public record PatchMeRequest(String language, String avatarId, Long chipBalance) {
  }

  public record SaveWriteRequest(String name, Integer schemaVersion, JsonElement payload) {
  }

  public record SaveResponse(long id, long userId, String name, int schemaVersion,
                             JsonElement payload, Instant createdAt, Instant updatedAt) {
  }

  public record SaveListResponse(int quota, int used, List<SaveResponse> saves) {
  }
}
