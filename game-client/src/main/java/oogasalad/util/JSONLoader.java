package oogasalad.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Generic JSON file reader (wraps Gson/Jackson).
 *
 * @author Ashley Ruan
 */
public class JSONLoader {

  private final Gson gson;

  public JSONLoader() {
    this.gson = new GsonBuilder().create();
  }

  public JSONLoader(Gson gson) {
    this.gson = Objects.requireNonNull(gson, "gson");
  }

  /**
   * Loads JSON from either a classpath resource or a filesystem path.
   *
   * <p>Resolution order:
   * <ul>
   *   <li>If {@code resourceOrPath} exists as a filesystem path, read it.</li>
   *   <li>Else try to read it as a classpath resource (with or without leading '/').</li>
   * </ul>
   *
   * @param resourceOrPath path like {@code data/games/default/blackjack.json}
   * @param clazz target type
   * @return parsed object
   */
  public <T> T load(String resourceOrPath, Class<T> clazz) {
    Objects.requireNonNull(resourceOrPath, "resourceOrPath");
    Objects.requireNonNull(clazz, "clazz");

    Path p = ResourcePaths.resolveDataPrefixPath(resourceOrPath);
    if (Files.exists(p)) {
      try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
        return gson.fromJson(r, clazz);
      } catch (IOException e) {
        throw new IllegalArgumentException("Failed to read JSON file: " + resourceOrPath, e);
      }
    }

    String normalized = resourceOrPath.startsWith("/") ? resourceOrPath : "/" + resourceOrPath;
    try (InputStream in = JSONLoader.class.getResourceAsStream(normalized)) {
      if (in == null) {
        throw new IllegalArgumentException("JSON not found (file or classpath): " + resourceOrPath);
      }
      try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
        return gson.fromJson(r, clazz);
      }
    } catch (IOException e) {
      throw new IllegalArgumentException("Failed to read JSON resource: " + resourceOrPath, e);
    }
  }
}
