package oogasalad.model.engine;

import java.util.Objects;
import java.util.Random;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;

/**
 * Minimal engine wrapper that holds rules + mutable table state.
 *
 * <p>This is intentionally small: it supports configuration/wiring from JSON and lets controllers
 * access the configured rules and table. More features (observers, action dispatch, turn loop) can
 * be layered on later.
 */
public final class GameEngine {

  private final GameRules rules;
  private final GameTable table;
  private final Random random;

  public GameEngine(GameRules rules, GameTable table, Random random) {
    this.rules = Objects.requireNonNull(rules, "rules");
    this.table = Objects.requireNonNull(table, "table");
    this.random = Objects.requireNonNull(random, "random");
  }

  public GameRules rules() {
    return rules;
  }

  public GameTable table() {
    return table;
  }

  public Random random() {
    return random;
  }

  public void setupTable() {
    rules.setupTable(table, random);
  }
}
