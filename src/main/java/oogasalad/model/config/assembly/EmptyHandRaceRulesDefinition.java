package oogasalad.model.config.assembly;

import oogasalad.model.config.GameConfig;
import oogasalad.model.rules.GameRules;
import oogasalad.model.uno.UnoRules;
import oogasalad.util.JSONLoader;

/**
 * Assembly definition for empty-hand race games (uno-like).
 *
 * @author Allen Yao
 */
public final class EmptyHandRaceRulesDefinition implements RulesAssemblyDefinition {

  @Override
  public GameRules assemble(GameConfig config, JSONLoader loader) {
    String gameId = (config.gameId() != null && !config.gameId().isBlank()) ? config.gameId() : "uno";
    return new UnoRules(gameId, oogasalad.model.config.UnoConfigMapper.fromGameConfig(config), new java.util.Random());
  }
}
