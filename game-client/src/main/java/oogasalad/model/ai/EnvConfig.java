package oogasalad.model.ai;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Loads key-value pairs from a {@code .env} file at the project root. Falls back to
 * {@link System#getenv(String)} if the file is missing or a key is absent.
 *
 * <p>This avoids adding a third-party dotenv dependency while keeping API keys out of source.
 *
 * @author Brian Chen
 */
public final class EnvConfig {

  private static final Logger LOG = LogManager.getLogger(EnvConfig.class);
  private static final Map<String, String> ENV = new HashMap<>();

  static {
    Path envPath = Path.of(".env");
    if (Files.exists(envPath)) {
      loadEnvFile(envPath);
    } else {
      LOG.debug(".env file not found at {}, relying on system environment",
          envPath.toAbsolutePath());
    }
  }

  private EnvConfig() {
  }

  /**
   * Returns the value for the given key, checking the {@code .env} file first, then the
   * system environment.
   *
   * @param key the environment variable name (e.g. "API_KEY")
   * @return the value, or {@code null} if not found in either source
   */
  public static String get(String key) {
    String value = ENV.get(key);
    if (value == null) {
      value = System.getenv(key);
    }
    return value;
  }

  /**
   * Returns true if a non-blank value exists for the given key.
   */
  public static boolean isPresent(String key) {
    String value = get(key);
    return value != null && !value.isBlank();
  }

  private static void loadEnvFile(Path path) {
    try (BufferedReader reader = Files.newBufferedReader(path)) {
      String line;
      while ((line = reader.readLine()) != null) {
        line = line.trim();
        if (line.isEmpty() || line.startsWith("#")) {
          continue;
        }
        int eq = line.indexOf('=');
        if (eq > 0) {
          String key = line.substring(0, eq).trim();
          String value = line.substring(eq + 1).trim();
          // Strip optional surrounding quotes
          if (value.length() >= 2
              && ((value.startsWith("\"") && value.endsWith("\""))
              || (value.startsWith("'") && value.endsWith("'")))) {
            value = value.substring(1, value.length() - 1);
          }
          ENV.put(key, value);
        }
      }
      LOG.info("Loaded {} key(s) from .env file at {}", ENV.size(), path.toAbsolutePath());
    } catch (IOException e) {
      LOG.warn("Failed to read .env file: {}", e.getMessage());
    }
  }
}
