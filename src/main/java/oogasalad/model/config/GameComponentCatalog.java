package oogasalad.model.config;

import oogasalad.model.rules.composable.BettingComponent;

/**
 * Resolves config-declared component IDs to runtime component implementations.
 *
 * @author Allen Yao
 */
public final class GameComponentCatalog {

  public static final String STANDARD_BETTING = BettingComponents.STANDARD_BETTING;

  private GameComponentCatalog() {}

  public static BettingComponent resolveBettingComponent(GameConfig config, boolean required) {
    String componentId = null;
    if (config.components() != null) {
      componentId = config.components().bettingComponent();
    }
    if (componentId == null || componentId.isBlank()) {
      if (!required) {
        return null;
      }
      componentId = STANDARD_BETTING;
    }
    return BettingComponents.resolve(componentId);
  }
}
