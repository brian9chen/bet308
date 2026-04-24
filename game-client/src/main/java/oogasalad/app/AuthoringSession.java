package oogasalad.app;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.model.config.GameDefinitionWriter;
import oogasalad.model.config.GameValidator;
import oogasalad.util.ResourcePaths;

/**
 * Application-layer service that owns all file I/O and validation for the authoring environment.
 *
 * <p>{@link oogasalad.view.authoring.AuthoringView} delegates all disk access and validation here,
 * keeping itself a pure UI component with no knowledge of the filesystem or model validation rules.
 *
 * @author Allen Yao
 */
public class AuthoringSession {

  private static final Logger LOG = Logger.getLogger(AuthoringSession.class.getName());
  private static final Path GAMES_DIR = ResourcePaths.gamesRoot();

  private Path currentFile;

  /**
   * Returns the names of all {@code *.json} files found in the games root directory, sorted
   * alphabetically. Returns an empty list if the directory does not exist or cannot be read.
   */
  public List<String> discoverGameFiles() {
    if (!Files.isDirectory(GAMES_DIR)) {
      return List.of();
    }
    List<String> names = new ArrayList<>();
    try (DirectoryStream<Path> stream = Files.newDirectoryStream(GAMES_DIR, "*.json")) {
      for (Path entry : stream) {
        names.add(entry.getFileName().toString());
      }
    } catch (IOException e) {
      return List.of();
    }
    Collections.sort(names);
    return names;
  }

  /**
   * Loads a game definition by filename (relative to the games root directory). Updates the
   * {@link #currentFile} tracking on success.
   *
   * @param filename e.g. {@code "poker.json"}
   * @return the loaded definition
   * @throws IOException if the file cannot be read or parsed
   */
  public GameDefinition loadByName(String filename) throws IOException {
    Path file = GAMES_DIR.resolve(filename);
    GameDefinition def = new GameDefinitionLoader().load(file);
    new GameValidator().validateAndLog(LOG, file.toString(), def);
    this.currentFile = file;
    return def;
  }

  /** Returns the path of the file currently open for editing, or {@code null} if none. */
  public Path getCurrentFile() {
    return currentFile;
  }

  /** Sets the currently open file (called when the view opens an externally-loaded definition). */
  public void setCurrentFile(Path file) {
    this.currentFile = file;
  }

  /** Clears the current file, indicating the editor holds an unsaved or template-based game. */
  public void clearCurrentFile() {
    this.currentFile = null;
  }

  /**
   * Returns the current file for layout hints, falling back to a sensible default when no file
   * has been set yet.
   */
  public Path resolveLayoutHint() {
    return currentFile != null ? currentFile : GAMES_DIR.resolve("unsaved_game.json");
  }

  /**
   * Writes {@code def} to disk. Defaults to {@code new_game.json} in the games root when no
   * current file has been set, and updates {@link #currentFile} on success.
   *
   * @return the path that was written
   * @throws IOException if writing fails
   */
  public Path save(GameDefinition def) throws IOException {
    if (currentFile == null) {
      currentFile = GAMES_DIR.resolve("new_game.json");
    }
    new GameDefinitionWriter().write(def, currentFile);
    return currentFile;
  }

  /**
   * Derives card-type definitions from the deck source file. Falls back to an empty map on failure
   * so authoring can continue without blocking the user.
   *
   * @param deckSource path (relative to the game file) of the deck source CSV/JSON
   * @param rankValues rank-to-value mapping collected from the table panel
   * @return a map from card-type id to {@link CardTemplate}, never {@code null}
   */
  public Map<String, CardTemplate> synthesizeCardTypes(
      String deckSource, Map<String, List<Integer>> rankValues) {
    Path baseDir = currentFile != null ? currentFile.getParent() : GAMES_DIR;
    try {
      return new GameDefinitionLoader()
          .synthesizeCardTypesFromDeckSource(baseDir, deckSource, rankValues);
    } catch (RuntimeException ex) {
      LOG.log(Level.WARNING, "Deck card synthesis failed: {0}", ex.getMessage());
      return Map.of();
    }
  }

  /**
   * Validates the definition using {@link GameValidator} and returns the list of issue strings.
   */
  public List<String> validate(GameDefinition def) {
    return new GameValidator().validate(def);
  }

  /**
   * Returns {@code true} when any issue in {@code issues} has {@code [ERROR]} severity.
   */
  public boolean hasErrors(List<String> issues) {
    return GameValidator.hasErrors(issues);
  }
}
