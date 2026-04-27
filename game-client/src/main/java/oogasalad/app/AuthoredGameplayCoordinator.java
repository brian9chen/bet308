package oogasalad.app;

import java.util.List;
import java.util.Random;
import java.util.function.Supplier;
import oogasalad.model.ai.llm.LLMClient;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.model.authoring.GameDefinition;

/**
 * Builds and seeds local authored gameplay sessions.
 *
 * @author Lydia Jung
 */
public final class AuthoredGameplayCoordinator {

  private final GameplaySessionManager gameplaySessionManager;
  private final Supplier<LLMClient> llmClientSupplier;

  public AuthoredGameplayCoordinator(
      GameplaySessionManager gameplaySessionManager,
      Supplier<LLMClient> llmClientSupplier) {
    this.gameplaySessionManager = gameplaySessionManager;
    this.llmClientSupplier = llmClientSupplier;
  }

  public AuthoredGameEngine createEngine(
      GameDefinition definition, String playerName, long chipBalance, boolean guest) {
    AuthoredGameEngine engine =
        new AuthoredGameEngine(definition, List.of(playerName), new Random(), llmClientSupplier.get());
    gameplaySessionManager.applyChipBalanceToEngine(engine, playerName, chipBalance, guest);
    return engine;
  }
}
