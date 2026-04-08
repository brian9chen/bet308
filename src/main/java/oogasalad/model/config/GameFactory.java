package oogasalad.model.config;

import java.util.List;
import java.util.Objects;
import java.util.Random;
import oogasalad.model.engine.GameEngine;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.table.RulesTableState;
import oogasalad.model.table.UnoRulesTableState;
import oogasalad.util.JSONLoader;

/**
 * Builds a GameEngine from a config path using component-registry assembly.
 *
 * @author Ashley Ruan
 * @author Larry
 * @author Brian Chen
 */
public class GameFactory {

  private final JSONLoader loader;

  public GameFactory() {
    this(new JSONLoader());
  }

  public GameFactory(JSONLoader loader) {
    this.loader = Objects.requireNonNull(loader, "loader");
  }

  /**
   * Loads a game config JSON and assembles game rules from its declared components.
   */
  public GameEngine createEngine(String configPath, List<String> seatOrder, int startingBalance) {
    Objects.requireNonNull(configPath, "configPath");
    Objects.requireNonNull(seatOrder, "seatOrder");

    GameConfig gameConfig = loader.load(configPath, GameConfig.class);
    if (gameConfig == null) {
      throw new IllegalArgumentException("Invalid config: could not load game config");
    }
    return buildEngine(gameConfig, seatOrder, startingBalance);
  }

  /**
   * Builds a configured blackjack engine by reading the given game config JSON and its referenced
   * deck JSON.
   *
   * @param blackjackConfigPath path like {@code data/games/blackjack.json}
   * @param seatOrder player ids in turn order (dealer not included)
   * @param startingBalance starting chips per player
   */
  public GameEngine createBlackjackEngine(
      String blackjackConfigPath, List<String> seatOrder, int startingBalance) {
    Objects.requireNonNull(blackjackConfigPath, "blackjackConfigPath");
    Objects.requireNonNull(seatOrder, "seatOrder");

    GameConfig gameConfig = loader.load(blackjackConfigPath, GameConfig.class);
    if (gameConfig == null || gameConfig.blackjack() == null) {
      throw new IllegalArgumentException("Invalid blackjack config: missing 'blackjack' section");
    }

    return buildEngine(gameConfig, seatOrder, startingBalance);
  }

  private GameEngine buildEngine(
      GameConfig gameConfig, List<String> seatOrder, int startingBalance) {
    AssembledGameRules assembledGame = GameRulesAssembler.assembleGame(gameConfig, loader);
    GameRules rules = assembledGame.rules();
    var table = createTable(gameConfig, seatOrder, startingBalance);
    GameEngine engine = new GameEngine(rules, table, new Random(), assembledGame.descriptor());
    engine.setupTable();
    return engine;
  }

  private static GameTable createTable(
      GameConfig gameConfig, List<String> seatOrder, int startingBalance) {
    if ("uno".equals(gameConfig.gameType())) {
      return new UnoRulesTableState(seatOrder, startingBalance);
    }
    return new RulesTableState(seatOrder, startingBalance);
  }
}
