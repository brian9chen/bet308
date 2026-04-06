package oogasalad.model.config;

import java.util.List;
import java.util.Objects;
import java.util.Random;
import oogasalad.model.engine.GameEngine;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.blackjack.BlackjackRuleFactory;
import oogasalad.model.rules.blackjack.BlackjackRules;
import oogasalad.model.rules.poker.PokerRules;
import oogasalad.model.table.RulesTableState;
import oogasalad.model.table.UnoRulesTableState;
import oogasalad.model.uno.UnoRules;
import oogasalad.util.JSONLoader;

/**
 * Builds a GameEngine from a config path. Dispatches on {@code gameType} to the correct rule
 * builder so callers don't need to know which game they're loading.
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
   * Loads a game config JSON, reads {@code gameType}, and dispatches to the appropriate rule
   * builder. This is the primary entry point for creating engines from data files.
   *
   * @param configPath path to a game JSON (e.g. {@code data/games/blackjack.json})
   * @param seatOrder  player ids in turn order (dealer not included)
   * @param startingBalance starting chips per player
   * @return a fully initialized GameEngine ready for play
   * @throws IllegalArgumentException if the game type is unknown or the config is malformed
   */
  public GameEngine createEngine(String configPath, List<String> seatOrder, int startingBalance) {
    Objects.requireNonNull(configPath, "configPath");
    Objects.requireNonNull(seatOrder, "seatOrder");

    GameConfig gameConfig = loader.load(configPath, GameConfig.class);
    if (gameConfig == null || gameConfig.gameType() == null) {
      throw new IllegalArgumentException("Invalid config: missing gameType");
    }

    return switch (gameConfig.gameType()) {
      case "blackjack" -> buildBlackjackEngine(gameConfig, seatOrder, startingBalance);
      case "poker" -> buildPokerEngine(gameConfig, seatOrder, startingBalance);
      case "uno" -> buildUnoEngine(gameConfig, seatOrder, startingBalance);
      default -> throw new IllegalArgumentException(
          "Unsupported game type: " + gameConfig.gameType());
    };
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

    return buildBlackjackEngine(gameConfig, seatOrder, startingBalance);
  }

  private GameEngine buildBlackjackEngine(
      GameConfig gameConfig, List<String> seatOrder, int startingBalance) {
    if (gameConfig.blackjack() == null) {
      throw new IllegalArgumentException("Invalid blackjack config: missing 'blackjack' section");
    }

    BlackjackRuleConfig ruleConfig = BlackjackRuleConfigMapper.fromGameConfig(gameConfig, loader);
    BlackjackRules rules = BlackjackRuleFactory.create(ruleConfig);

    RulesTableState table = new RulesTableState(seatOrder, startingBalance);
    GameEngine engine = new GameEngine((GameRules) rules, table, new Random());
    engine.setupTable();
    return engine;
  }

  private GameEngine buildPokerEngine(
      GameConfig gameConfig, List<String> seatOrder, int startingBalance) {
    if (gameConfig.poker() == null) {
      throw new IllegalArgumentException("Invalid poker config: missing 'poker' section");
    }
    GameConfig.Poker pk = gameConfig.poker();
    String gameId = (gameConfig.gameId() != null && !gameConfig.gameId().isBlank())
        ? gameConfig.gameId() : "poker";
    PokerRules rules = new PokerRules(
        gameId, pk.smallBlind(), pk.bigBlind(), pk.holeCardCount(), pk.communityCardCount());
    RulesTableState table = new RulesTableState(seatOrder, startingBalance);
    GameEngine engine = new GameEngine((GameRules) rules, table, new Random());
    engine.setupTable();
    return engine;
  }

  private GameEngine buildUnoEngine(
      GameConfig gameConfig, List<String> seatOrder, int startingBalance) {
    String gameId =
        gameConfig.gameId() != null && !gameConfig.gameId().isBlank()
            ? gameConfig.gameId()
            : "uno";
    Random random = new Random();
    UnoRules rules =
        new UnoRules(gameId, UnoConfigMapper.fromGameConfig(gameConfig), random);
    UnoRulesTableState table = new UnoRulesTableState(seatOrder, startingBalance);
    GameEngine engine = new GameEngine((GameRules) rules, table, random);
    engine.setupTable();
    return engine;
  }
}
