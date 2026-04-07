package oogasalad.app;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Scans {@code data/games/} for JSON game configurations and produces a list of
 * {@link GameInfo} records that the view can render as selectable tiles.
 *
 * <p>A game is marked <em>available</em> when its JSON contains a nested rules object
 * keyed by {@code gameType} (e.g. a {@code "blackjack":{...}} section). Games without
 * that section are treated as coming-soon placeholders.
 *
 * <p>Player counts for the selection grid: {@code minPlayers}/{@code maxPlayers} may appear at
 * the root and/or inside the nested object named {@code gameType}. Values in the nested section
 * override the root when present, so UNO can declare limits only under {@code "uno"} without
 * duplicating them at the root.
 *
 * @author Allen Yao
 * @author Brian Chen
 * @author Michael Setji
 */
public class GameSelectController {

  private static final Logger LOG = Logger.getLogger(GameSelectController.class.getName());
  private static final Path GAMES_DIR = Path.of("data", "games");

  /**
   * Immutable snapshot of one game's display metadata.
   *
   * @param gameType    internal identifier (e.g. "blackjack")
   * @param displayName user-visible name
   * @param description short blurb shown under the name
   * @param minPlayers  minimum players
   * @param maxPlayers  maximum players
   * @param available   true if the game engine supports this type
   */
  public record GameInfo(
      String gameType,
      String displayName,
      String description,
      int minPlayers,
      int maxPlayers,
      boolean available
  ) {}

  /**
   * Scans {@code data/games/} and returns metadata for every {@code .json} file found.
   * Malformed or unreadable files are logged and skipped.
   *
   * @param uiText resource bundle used for resolving localized display names and descriptions
   * @return unmodifiable list of game info records
   */
  public List<GameInfo> loadAvailableGames(ResourceBundle uiText) {
    if (!Files.isDirectory(GAMES_DIR)) {
      return List.of();
    }
    List<GameInfo> games = new ArrayList<>();
    try (DirectoryStream<Path> stream = Files.newDirectoryStream(GAMES_DIR, "*.json")) {
      for (Path path : stream) {
        GameInfo info = parseGameFile(path, uiText);
        if (info != null) {
          games.add(info);
        }
      }
    } catch (IOException e) {
      LOG.log(Level.WARNING, "Failed to scan games directory: " + GAMES_DIR, e);
    }
    return List.copyOf(games);
  }

  private GameInfo parseGameFile(Path path, ResourceBundle uiText) {
    try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
      JsonElement element = JsonParser.parseReader(reader);
      if (!element.isJsonObject()) {
        return null;
      }
      JsonObject root = element.getAsJsonObject();
      if (root.entrySet().isEmpty()) {
        return null;
      }

      String gameType = getStringOr(root, "gameType",
          stripExtension(path.getFileName().toString()));

      String displayName = resolveLocalized(uiText, "game.name." + gameType,
          getStringOr(root, "displayName", capitalize(gameType)));
      String description = resolveLocalized(uiText, "game.desc." + gameType,
          getStringOr(root, "description", ""));

      int minPlayers = getIntOr(root, "minPlayers", 1);
      int maxPlayers = getIntOr(root, "maxPlayers", 4);
      if (root.has(gameType) && root.get(gameType).isJsonObject()) {
        JsonObject section = root.getAsJsonObject(gameType);
        minPlayers = getIntOr(section, "minPlayers", minPlayers);
        maxPlayers = getIntOr(section, "maxPlayers", maxPlayers);
      }

      boolean available = root.has(gameType) && root.get(gameType).isJsonObject()
          && !root.getAsJsonObject(gameType).entrySet().isEmpty();

      return new GameInfo(gameType, displayName, description, minPlayers, maxPlayers, available);
    } catch (Exception e) {
      LOG.log(Level.WARNING, "Skipping malformed game file: " + path, e);
      return null;
    }
  }

  private static String resolveLocalized(ResourceBundle bundle, String key, String fallback) {
    return bundle.containsKey(key) ? bundle.getString(key) : fallback;
  }

  private static String capitalize(String s) {
    if (s == null || s.isEmpty()) {
      return s;
    }
    return Character.toUpperCase(s.charAt(0)) + s.substring(1);
  }

  private static String stripExtension(String filename) {
    int dot = filename.lastIndexOf('.');
    return dot > 0 ? filename.substring(0, dot) : filename;
  }

  private static String getStringOr(JsonObject obj, String key, String fallback) {
    return obj.has(key) && obj.get(key).isJsonPrimitive()
        ? obj.get(key).getAsString() : fallback;
  }

  private static int getIntOr(JsonObject obj, String key, int fallback) {
    return obj.has(key) && obj.get(key).isJsonPrimitive()
        ? obj.get(key).getAsInt() : fallback;
  }
}
