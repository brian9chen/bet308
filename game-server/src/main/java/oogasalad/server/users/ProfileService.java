package oogasalad.server.users;

import java.util.Optional;

/**
 * Applies partial profile updates on behalf of the HTTP layer. Returns a sealed result so the
 * controller can map each case to an exact status code without interpreting exception messages.
 *
 * <p>Validation rules:
 * <ul>
 *   <li>{@code language} (if present) must be in {@link ProfileCatalog#SUPPORTED_LANGUAGES}</li>
 *   <li>{@code avatarId} (if present) must be in {@link ProfileCatalog#AVATAR_IDS}</li>
 *   <li>{@code chipBalance} (if present) must be {@code >= 0}</li>
 * </ul>
 * A null field means "do not change this column", enabling PATCH semantics.
 *
 * @author Andrew Li
 */
public final class ProfileService {

  public sealed interface UpdateResult {
    record Success(User user) implements UpdateResult {}

    record InvalidInput(String message) implements UpdateResult {}

    record NotFound() implements UpdateResult {}
  }

  public record ProfilePatch(String language, String avatarId, Long chipBalance) {
  }

  private final UserRepository users;

  public ProfileService(UserRepository users) {
    this.users = users;
  }

  public UpdateResult update(long userId, ProfilePatch patch) {
    if (patch == null) {
      return new UpdateResult.InvalidInput("request body is required");
    }
    Optional<String> error = validate(patch);
    if (error.isPresent()) {
      return new UpdateResult.InvalidInput(error.get());
    }

    Optional<User> updated =
        users.updateProfile(userId, patch.language(), patch.avatarId(), patch.chipBalance());
    return updated
        .<UpdateResult>map(UpdateResult.Success::new)
        .orElseGet(UpdateResult.NotFound::new);
  }

  private static Optional<String> validate(ProfilePatch patch) {
    if (patch.language() != null && !ProfileCatalog.isLanguageSupported(patch.language())) {
      return Optional.of("language is not supported");
    }
    if (patch.avatarId() != null && !ProfileCatalog.isAvatar(patch.avatarId())) {
      return Optional.of("avatarId is not a known avatar");
    }
    if (patch.chipBalance() != null && patch.chipBalance() < 0) {
      return Optional.of("chipBalance must be non-negative");
    }
    return Optional.empty();
  }
}
