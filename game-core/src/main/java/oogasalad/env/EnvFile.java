package oogasalad.env;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Reads simple {@code KEY=VALUE} lines from a {@code .env} file next to the project root (or
 * one level up, for multi-module layouts). {@link #get(String)} falls back to
 * {@link System#getenv(String)} when a key is absent from the file. A single loader is shared
 * between the JavaFX client and the HTTP server so one {@code .env} drives both modules.
 */
public final class EnvFile {

  private static final Map<String, String> ENTRIES = loadDefault();

  private EnvFile() {
  }

  public static String get(String key) {
    String fileValue = ENTRIES.get(key);
    if (fileValue != null && !fileValue.isBlank()) {
      return fileValue;
    }
    return System.getenv(key);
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
        String key = trimmed.substring(0, eq).trim();
        String value = trimmed.substring(eq + 1).trim();
        if (value.length() >= 2
            && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) {
          value = value.substring(1, value.length() - 1);
        }
        result.put(key, value);
      }
    } catch (IOException ignored) {
      // fall back to process environment
    }
    return result;
  }

  private static Map<String, String> loadDefault() {
    Path cwd = Path.of(".env");
    Map<String, String> fromCwd = loadFromPath(cwd);
    if (!fromCwd.isEmpty()) {
      return fromCwd;
    }
    Path parent = Path.of("..", ".env");
    return loadFromPath(parent);
  }
}
