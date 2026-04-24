package oogasalad.model.advice.poker;

import java.util.List;
import java.util.Objects;
import oogasalad.model.advice.LLMAdviceEngine.AdvicePromptBuilder;
import oogasalad.model.ai.ActionEntry;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;

/**
 * Builds a poker-specific advice prompt for human players.
 *
 * <p>The prompt asks the LLM to return strict JSON so downstream parsing in {@code LLMAdviceEngine}
 * remains deterministic.
 *
 * @author Carrie Hang
 */
public class PokerAdvicePromptBuilder implements AdvicePromptBuilder {

  private static final String SYSTEM_PREAMBLE = """
      You are an expert Texas Hold'em poker coach helping a human player choose their next action.
      Use only the provided game state and legal actions.

      You MUST return valid JSON with this exact shape:
      {
        "suggestedAction": "<one legal action in lowercase>",
        "raiseAmount": <integer only when suggestedAction is "raise", otherwise omit>,
        "rationale": "<1-3 concise sentences>",
        "confidence": "<high|medium|low>"
      }

      Rules:
      - suggestedAction must be one of the legal actions exactly.
      - Do not include markdown, code fences, or extra keys.
      - If action is not "raise", do not include raiseAmount.
      - Keep rationale concise and practical for a human decision.
      """;

  @Override
  public String buildSystemMessage() {
    return SYSTEM_PREAMBLE;
  }

  @Override
  public String buildPrompt(GameContext context, HandActionLog actionLog, List<String> legalActions) {
    Objects.requireNonNull(context, "context");
    Objects.requireNonNull(legalActions, "legalActions");

    StringBuilder prompt = new StringBuilder();
    prompt.append("=== GAME STATE ===\n");
    prompt.append(context.toPromptFragment()).append("\n");

    if (actionLog != null && !actionLog.isEmpty()) {
      prompt.append("=== HAND ACTION HISTORY ===\n");
      appendActionHistory(prompt, context, actionLog);
      prompt.append("\n");
    }

    prompt.append("=== YOUR LEGAL ACTIONS ===\n");
    prompt.append(String.join(", ", legalActions)).append("\n\n");

    prompt.append("Provide the best recommendation now in valid JSON only.");
    return prompt.toString();
  }

  private void appendActionHistory(StringBuilder sb, GameContext context, HandActionLog log) {
    String currentPhase = null;
    for (ActionEntry entry : log.entries()) {
      if (!entry.phase().equals(currentPhase)) {
        currentPhase = entry.phase();
        sb.append("  --- ").append(formatPhase(currentPhase)).append(" ---\n");
      }
      String actor = context.actionHistoryActorLabel(entry.playerId());
      sb.append("  ").append(actor).append(" ").append(entry.action());
      if (entry.amount().isPresent()) {
        sb.append(" ").append(entry.amount().getAsInt());
      }
      sb.append("\n");
    }
  }

  private String formatPhase(String phase) {
    return switch (phase) {
      case "preFlop" -> "Pre-Flop";
      case "flop" -> "Flop";
      case "turn" -> "Turn";
      case "river" -> "River";
      default -> phase;
    };
  }
}
