package oogasalad.model.ai;

import java.util.List;
import oogasalad.model.advice.LLMAdviceEngine.AdvicePromptBuilder;
import oogasalad.model.advice.LLMAdviceService.GameContextFactory;
import oogasalad.model.advice.poker.PokerAdvicePromptBuilder;
import oogasalad.model.advice.pokemon.PokemonAdvicePromptBuilder;
import oogasalad.model.advice.uno.UnoAdvicePromptBuilder;
import oogasalad.model.ai.poker.PokerGameContext;
import oogasalad.model.ai.poker.PokerPromptBuilder;
import oogasalad.model.ai.pokemon.PokemonFallbackEngine;
import oogasalad.model.ai.pokemon.PokemonGameContext;
import oogasalad.model.ai.pokemon.PokemonPromptBuilder;
import oogasalad.model.ai.uno.UnoFallbackEngine;
import oogasalad.model.ai.uno.UnoGameContext;
import oogasalad.model.ai.uno.UnoPromptBuilder;
import oogasalad.model.authoring.profile.AiProfile;
import oogasalad.model.runtime.GameState;

/**
 * Built-in AI profile support modules.
 *
 * @author Allen Yao
 */
final class BuiltinAiProfileSupport {

  private static final List<AiProfileSupport> STANDARD_SUPPORT = List.of(
      support(
          AiProfile.POKER,
          PokerGameContext::fromGameState,
          AlwaysCallEngine::new,
          PokerPromptBuilder::new,
          PokerAdvicePromptBuilder::new,
          PokerGameContext::fromGameState),
      support(
          AiProfile.UNO,
          UnoGameContext::fromGameState,
          UnoFallbackEngine::new,
          UnoPromptBuilder::new,
          UnoAdvicePromptBuilder::new,
          UnoGameContext::fromGameState),
      support(
          AiProfile.POKEMON,
          PokemonGameContext::fromGameState,
          PokemonFallbackEngine::new,
          PokemonPromptBuilder::new,
          PokemonAdvicePromptBuilder::new,
          PokemonGameContext::fromGameState));

  private BuiltinAiProfileSupport() {}

  static void registerAll(AiProfileSupportRegistry registry) {
    STANDARD_SUPPORT.forEach(registry::register);
  }

  static List<AiProfile> standardProfiles() {
    return STANDARD_SUPPORT.stream().map(AiProfileSupport::profile).toList();
  }

  private static AiProfileSupport support(
      AiProfile profile,
      PlayContextFactory playContextFactory,
      EngineFactory fallbackFactory,
      PromptFactory promptFactory,
      AdvicePromptFactory advicePromptFactory,
      GameContextFactory adviceContextFactory) {
    return new AiProfileSupport() {
      @Override
      public AiProfile profile() {
        return profile;
      }

      @Override
      public GameContext createContext(GameState gameState, String playerId) {
        return playContextFactory.create(gameState, playerId);
      }

      @Override
      public AIDecisionEngine fallbackEngine() {
        return fallbackFactory.create();
      }

      @Override
      public PromptBuilder promptBuilder() {
        return promptFactory.create();
      }

      @Override
      public AdvicePromptBuilder advicePromptBuilder() {
        return advicePromptFactory.create();
      }

      @Override
      public GameContextFactory adviceContextFactory() {
        return adviceContextFactory;
      }
    };
  }

  @FunctionalInterface
  private interface PlayContextFactory {
    GameContext create(GameState gameState, String playerId);
  }

  @FunctionalInterface
  private interface EngineFactory {
    AIDecisionEngine create();
  }

  @FunctionalInterface
  private interface PromptFactory {
    PromptBuilder create();
  }

  @FunctionalInterface
  private interface AdvicePromptFactory {
    AdvicePromptBuilder create();
  }
}
