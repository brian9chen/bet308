package oogasalad.env;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Loads {@code KEY=VALUE} lines from a {@code .env} file (current working directory, then
 * {@code ../.env} for multi-module layouts e.g. {@code game-client} with a repo-root file).
 * {@link #get(String)} returns a non-blank file value if present, otherwise
 * {@link System#getenv(String)}. Use {@link #isPresent(String)} for API keys and feature flags.
 *
 * <p>Single shared loader for the JavaFX client, HTTP server, and LLM/AI code—no third-party
 * dotenv dependency.
 *
 * @author Andrew Li
 */
public final class EnvFile {

  private static final Logger LOG = LogManager.getLogger(EnvFile.class);
  private static final Map<String, String> ENTRIES = loadDefault();

  private EnvFile() {
  }

  /**
   * @return a non-blank file value, else the system environment value, or {@code null} if
   *     neither is set. Blank values in a file are ignored so the process environment can
   *     still supply the key.
   */
  public static String get(String key) {
    String fileValue = ENTRIES.get(key);
    if (fileValue != null && !fileValue.isBlank()) {
      return fileValue;
    }
    return System.getenv(key);
  }

  /** @return true if {@link #get(String)} is non-null and not blank. */
  public static boolean isPresent(String key) {
    String v = get(key);
    return v != null && !v.isBlank();
  }

  static Map<String, String> loadFromPath(Path path) {
    Map<String, String> result = new HashMap<>();
    if (!Files.exists(path)) {
      return result;
    }
    try (BufferedReader reader = Files.newBufferedReader(path)) {
      String line;
      while ((line = reader.readLine()) != null) {
        String trimmed = line.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("#")) {
          continue;
        }
        int eq = trimmed.indexOf('=');
        if (eq <= 0) {
          continue;
        }
        String k = trimmed.substring(0, eq).trim();
        String value = trimmed.substring(eq + 1).trim();
        if (value.length() >= 2
            && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) {
          value = value.substring(1, value.length() - 1);
        }
        result.put(k, value);
      }
    } catch (IOException e) {
      LOG.warn("Failed to read .env at {}: {}", path.toAbsolutePath(), e.getMessage());
    }
    return result;
  }

  private static Map<String, String> loadDefault() {
    Path cwd = Path.of(".env");
    Map<String, String> fromCwd = loadFromPath(cwd);
    if (!fromCwd.isEmpty()) {
      LOG.info("Loaded {} key(s) from .env at {}", fromCwd.size(), cwd.toAbsolutePath());
      return fromCwd;
    }
    Path parent = Path.of("..", ".env");
    Map<String, String> fromParent = loadFromPath(parent);
    if (!fromParent.isEmpty()) {
      LOG.info("Loaded {} key(s) from .env at {}", fromParent.size(), parent.toAbsolutePath());
    } else {
      LOG.debug("No .env in {} or {} — using process environment only",
          cwd.toAbsolutePath(), parent.toAbsolutePath().normalize());
    }
    return fromParent;
  }
}
