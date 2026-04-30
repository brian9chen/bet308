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
  private static final String KEY_THEME_ID = "themeId";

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
    Properties p = loadProperties();
    p.setProperty(KEY_TOKEN, token);
    if (baseUrl != null && !baseUrl.isBlank()) {
      p.setProperty(KEY_BASE_URL, baseUrl);
    }
    storeProperties(p);
  }

  public String loadToken() throws IOException {
    Properties p = loadProperties();
    return p.getProperty(KEY_TOKEN);
  }

  public String loadSavedBaseUrlOrNull() throws IOException {
    Properties p = loadProperties();
    return p.getProperty(KEY_BASE_URL);
  }

  public void saveThemeId(String themeId) throws IOException {
    Properties p = loadProperties();
    if (themeId == null || themeId.isBlank()) {
      p.remove(KEY_THEME_ID);
    } else {
      p.setProperty(KEY_THEME_ID, themeId);
    }
    if (p.isEmpty()) {
      clear();
      return;
    }
    storeProperties(p);
  }

  public String loadSavedThemeIdOrNull() throws IOException {
    Properties p = loadProperties();
    return p.getProperty(KEY_THEME_ID);
  }

  public void clear() throws IOException {
    Files.deleteIfExists(file);
  }

  private Properties loadProperties() throws IOException {
    Properties p = new Properties();
    if (!Files.isRegularFile(file)) {
      return p;
    }
    try (Reader r = Files.newBufferedReader(file)) {
      p.load(r);
    }
    return p;
  }

  private void storeProperties(Properties p) throws IOException {
    Files.createDirectories(file.getParent());
    try (Writer w = Files.newBufferedWriter(file)) {
      p.store(w, "Oogasalad session — local client preferences and token; do not commit this file");
    }
  }
}
