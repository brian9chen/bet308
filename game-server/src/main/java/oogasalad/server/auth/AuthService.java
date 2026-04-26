package oogasalad.server.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.regex.Pattern;
import oogasalad.server.users.User;
import oogasalad.server.users.UserRepository;

/**
 * Orchestrates account lifecycle: register, login, token resolution. Validation lives here so the
 * HTTP layer can stay dumb and translate results into status codes.
 *
 * @author Andrew Li
 */
public final class AuthService {

  public static final Duration SESSION_TTL = Duration.ofDays(30);

  private static final Pattern EMAIL_RE =
      Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
  private static final int MIN_PASSWORD_LEN = 8;
  private static final int MAX_EMAIL_LEN = 320;
  private static final int MAX_NAME_LEN = 120;

  public sealed interface RegisterResult {
    record Success(User user, String rawToken, Instant expiresAt) implements RegisterResult {}

    record InvalidInput(String message) implements RegisterResult {}

    record DuplicateEmail() implements RegisterResult {}
  }

  public sealed interface LoginResult {
    record Success(User user, String rawToken, Instant expiresAt) implements LoginResult {}

    record InvalidCredentials() implements LoginResult {}
  }

  private final UserRepository users;
  private final SessionRepository sessions;
  private final java.time.Clock clock;

  public AuthService(UserRepository users, SessionRepository sessions) {
    this(users, sessions, java.time.Clock.systemUTC());
  }

  public AuthService(UserRepository users, SessionRepository sessions, java.time.Clock clock) {
    this.users = users;
    this.sessions = sessions;
    this.clock = clock;
  }

  public RegisterResult register(String email, String displayName, String password) {
    Optional<String> error = validateRegistration(email, displayName, password);
    if (error.isPresent()) {
      return new RegisterResult.InvalidInput(error.get());
    }

    String passwordHash = PasswordHasher.hash(password);
    Optional<User> inserted = users.insert(email.trim(), displayName.trim(), passwordHash);
    if (inserted.isEmpty()) {
      return new RegisterResult.DuplicateEmail();
    }
    User user = inserted.get();
    IssuedToken issued = issueToken(user.id());
    return new RegisterResult.Success(user, issued.rawToken(), issued.expiresAt());
  }

  public LoginResult login(String email, String password) {
    if (email == null || password == null) {
      return new LoginResult.InvalidCredentials();
    }
    Optional<User> found = users.findByEmail(email);
    if (found.isEmpty()) {
      return new LoginResult.InvalidCredentials();
    }
    User user = found.get();
    if (!PasswordHasher.verify(password, user.passwordHash())) {
      return new LoginResult.InvalidCredentials();
    }
    IssuedToken issued = issueToken(user.id());
    return new LoginResult.Success(user, issued.rawToken(), issued.expiresAt());
  }

  /**
   * Returns the user currently authenticated by {@code rawToken}, or empty if the token is
   * missing, unknown, or expired.
   */
  public Optional<User> resolveUser(String rawToken) {
    if (rawToken == null || rawToken.isBlank()) {
      return Optional.empty();
    }
    return sessions.findActive(rawToken, Instant.now(clock))
        .flatMap(session -> users.findById(session.userId()));
  }

  private IssuedToken issueToken(long userId) {
    String raw = SessionTokens.generateRawToken();
    Instant expiresAt = Instant.now(clock).plus(SESSION_TTL);
    sessions.insert(raw, userId, expiresAt);
    return new IssuedToken(raw, expiresAt);
  }

  private static Optional<String> validateRegistration(String email, String displayName, String password) {
    if (email == null || !EMAIL_RE.matcher(email.trim()).matches()) {
      return Optional.of("email must be a valid address");
    }
    if (email.trim().length() > MAX_EMAIL_LEN) {
      return Optional.of("email is too long");
    }
    if (displayName == null || displayName.trim().isEmpty()) {
      return Optional.of("displayName is required");
    }
    if (displayName.trim().length() > MAX_NAME_LEN) {
      return Optional.of("displayName is too long");
    }
    if (password == null || password.length() < MIN_PASSWORD_LEN) {
      return Optional.of("password must be at least " + MIN_PASSWORD_LEN + " characters");
    }
    return Optional.empty();
  }

  private record IssuedToken(String rawToken, Instant expiresAt) {}
}
