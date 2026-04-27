package oogasalad.model.ai.pokemon;

import java.util.List;
import java.util.Objects;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.PromptBuilder;

/**
 * Minimal LLM prompt builder for Pokémon-style battlers. The fallback engine handles non-LLM AI
 * players; this prompt is only consumed when an LLM client is configured.
 *
 * @author Michael Lei
 */
public final class PokemonPromptBuilder implements PromptBuilder {

  private static final String SYSTEM_PREAMBLE = """
      You are an expert Pokémon battler AI. Choose the single best action.

      ## Decision Framework
      1. If your active Pokémon is fainted, switch to a healthy bench Pokémon.
      2. Otherwise, prefer damaging moves super-effective against the opponent's type.
      3. If your HP is below 1/3 max and a healing move is available, use it.
      4. Save status moves (poison/paralyze/burn) for high-HP opponents.

      ## Response Format
      Reply with EXACTLY ONE action token from the legal actions list. No explanation, no
      reasoning, no extra text.""";

  @Override
  public String buildSystemMessage() {
    return SYSTEM_PREAMBLE;
  }

  @Override
  public String buildPrompt(
      GameContext context, HandActionLog actionLog, List<String> legalActions) {
    Objects.requireNonNull(context, "context");
    Objects.requireNonNull(legalActions, "legalActions");
    StringBuilder sb = new StringBuilder();
    sb.append("=== GAME STATE ===\n").append(context.toPromptFragment()).append("\n");
    sb.append("=== LEGAL ACTIONS ===\n").append(String.join(", ", legalActions)).append("\n");
    return sb.toString();
  }
}
