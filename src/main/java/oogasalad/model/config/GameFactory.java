package oogasalad.model.config;

import java.util.List;
import java.util.Objects;
import java.util.Random;
import oogasalad.model.engine.GameEngine;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.blackjack.BlackjackRuleFactory;
import oogasalad.model.rules.blackjack.BlackjackRules;
import oogasalad.model.table.RulesTableState;
import oogasalad.util.JSONLoader;

/**
 * Builds a GameEngine from a config path.
 *
 * @author Ashley Ruan
 * @author Larry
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
   * Builds a configured blackjack engine by reading the given game config JSON and its referenced
   * deck JSON.
   *
   * @param blackjackConfigPath path like {@code data/games/blackjack.json}
   * @param seatOrder player ids in turn order (dealer not included)
   * @param startingBalance starting chips per player
   */
  public GameEngine createBlackjackEngine(String blackjackConfigPath, List<String> seatOrder, int startingBalance) {
    Objects.requireNonNull(blackjackConfigPath, "blackjackConfigPath");
    Objects.requireNonNull(seatOrder, "seatOrder");

    GameConfig gameConfig = loader.load(blackjackConfigPath, GameConfig.class);
    if (gameConfig == null || gameConfig.blackjack() == null) {
      throw new IllegalArgumentException("Invalid blackjack config: missing 'blackjack' section");
    }

    BlackjackRuleConfig ruleConfig = BlackjackRuleConfigMapper.fromGameConfig(gameConfig, loader);
    BlackjackRules rules = BlackjackRuleFactory.create(ruleConfig);

    RulesTableState table = new RulesTableState(seatOrder, startingBalance);

    // Rules.setupTable will call DeckFactory.createDeck() and replaceShoe(...).
    // DeckFactory returns a fresh copy each setup call, so the engine can reset cleanly.
    GameEngine engine = new GameEngine((GameRules) rules, table, new Random());
    engine.setupTable();
    return engine;
  }
}
