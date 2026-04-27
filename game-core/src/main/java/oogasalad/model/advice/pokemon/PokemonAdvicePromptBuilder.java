package oogasalad.model.advice.pokemon;

import java.util.List;
import java.util.Objects;
import oogasalad.model.advice.LLMAdviceEngine.AdvicePromptBuilder;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;

/**
 * Minimal advice prompt builder for human players in Pokémon-style battlers.
 *
 * @author Michael Lei
 */
public final class PokemonAdvicePromptBuilder implements AdvicePromptBuilder {

  private static final String SYSTEM_PREAMBLE = """
      You are an expert Pokémon battler coach helping a human player choose their next action.
      Use only the provided game state and legal actions.

      Return strict JSON with this shape:
      {
        "suggestedAction": "<one legal action>",
        "rationale": "<1-3 concise sentences>",
        "confidence": "<high|medium|low>"
      }
      No markdown, no code fences, no extra keys.""";

  @Override
  public String buildSystemMessage() {
    return SYSTEM_PREAMBLE;
  }

  @Override
  public String buildPrompt(
      GameContext context, HandActionLog actionLog, List<String> legalActions) {
    Objects.requireNonNull(context, "context");
    Objects.requireNonNull(legalActions, "legalActions");
    return "=== GAME STATE ===\n" + context.toPromptFragment()
        + "\n=== LEGAL ACTIONS ===\n" + String.join(", ", legalActions) + "\n";
  }
}
