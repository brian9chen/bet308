package oogasalad.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.util.ResourcePaths;
import org.junit.jupiter.api.Test;

/**
 * @author Lydia Jung
 */
class AuthoredGameplayCoordinatorTest {

  @Test
  void createEngine_AuthenticatedLargeChipBalance_AppliesCappedBalance() throws Exception {
    GameplaySessionManager sessionManager = new GameplaySessionManager();
    AuthoredGameplayCoordinator coordinator =
        new AuthoredGameplayCoordinator(sessionManager, () -> null);
    GameDefinition definition =
        new GameDefinitionLoader().load(ResourcePaths.resolveDataPrefixPath("data/games/default/blackjack.json"));

    AuthoredGameEngine engine =
        coordinator.createEngine(definition, "You", Long.MAX_VALUE, false);

    assertNotNull(engine);
    assertEquals(Integer.MAX_VALUE, engine.gameState().player("You").balance());
  }

  @Test
  void createEngine_GuestLargeChipBalance_DoesNotApplyChipBalance() throws Exception {
    GameplaySessionManager sessionManager = new GameplaySessionManager();
    AuthoredGameplayCoordinator coordinator =
        new AuthoredGameplayCoordinator(sessionManager, () -> null);
    GameDefinition definition =
        new GameDefinitionLoader().load(ResourcePaths.resolveDataPrefixPath("data/games/default/blackjack.json"));

    AuthoredGameEngine guestEngine =
        coordinator.createEngine(definition, "You", Long.MAX_VALUE, true);
    AuthoredGameEngine userEngine =
        coordinator.createEngine(definition, "You", Long.MAX_VALUE, false);

    assertNotEquals(
        userEngine.gameState().player("You").balance(),
        guestEngine.gameState().player("You").balance());
  }
}
