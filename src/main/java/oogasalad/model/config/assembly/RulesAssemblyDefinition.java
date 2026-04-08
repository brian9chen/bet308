package oogasalad.model.config.assembly;

import oogasalad.model.config.GameConfig;
import oogasalad.model.rules.GameRules;
import oogasalad.util.JSONLoader;

/**
 * Assembles a composed rules object from generic game config + component registry.
 *
 * @author Allen Yao
 */
public interface RulesAssemblyDefinition {

  GameRules assemble(GameConfig config, JSONLoader loader);
}
