package oogasalad.net;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Properties;

/**
 * Persists the opaque session token under the user's home directory ({@code ~/.oogasalad/}) so
 * coursework demos survive restarts without claiming OS keychain integration. Delete the file to
 * sign out.
 *
 * @author Andrew Li
 */
public final class SessionStore {

  private static final String DIR = ".oogasalad";
  private static final String FILE = "session.properties";

  private static final String KEY_TOKEN = "token";
  private static final String KEY_BASE_URL = "baseUrl";

  private final Path file;

  public SessionStore() {
    this(defaultPath());
  }

  SessionStore(Path file) {
    this.file = Objects.requireNonNull(file, "file");
  }

  public static Path defaultPath() {
    String home = System.getProperty("user.home");
    return Path.of(home, DIR, FILE);
  }

  public void saveToken(String token, String baseUrl) throws IOException {
    Properties p = new Properties();
    if (Files.isRegularFile(file)) {
      try (Reader r = Files.newBufferedReader(file)) {
        p.load(r);
      }
    }
    p.setProperty(KEY_TOKEN, token);
    if (baseUrl != null && !baseUrl.isBlank()) {
      p.setProperty(KEY_BASE_URL, baseUrl);
    }
    Files.createDirectories(file.getParent());
    try (Writer w = Files.newBufferedWriter(file)) {
      p.store(w, "Oogasalad session — token only; do not commit this file");
    }
  }

  public String loadToken() throws IOException {
    if (!Files.isRegularFile(file)) {
      return null;
    }
    Properties p = new Properties();
    try (Reader r = Files.newBufferedReader(file)) {
      p.load(r);
    }
    return p.getProperty(KEY_TOKEN);
  }

  public String loadSavedBaseUrlOrNull() throws IOException {
    if (!Files.isRegularFile(file)) {
      return null;
    }
    Properties p = new Properties();
    try (Reader r = Files.newBufferedReader(file)) {
      p.load(r);
    }
    return p.getProperty(KEY_BASE_URL);
  }

  public void clear() throws IOException {
    Files.deleteIfExists(file);
  }
}
