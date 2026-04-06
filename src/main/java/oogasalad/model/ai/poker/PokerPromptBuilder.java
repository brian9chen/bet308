package oogasalad.model.ai.poker;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import oogasalad.model.ai.ActionEntry;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.PromptBuilder;
import oogasalad.model.rules.ActionType;

/**
 * Builds a structured natural-language prompt for an LLM to play Texas Hold'em poker.
 * Encodes the full hand history, current game state, and legal actions into a format
 * that guides the model toward outputting a single, parseable action keyword.
 *
 * @author Brian Chen
 */
public class PokerPromptBuilder implements PromptBuilder {

  private static final String SYSTEM_PREAMBLE = """
      You are an expert Texas Hold'em poker player. You will be given the current game state \
      and the full action history for this hand. Your job is to choose the best action.

      IMPORTANT: You must respond with EXACTLY ONE of the legal actions listed. \
      If you choose RAISE, include the total raise-to amount (e.g. "RAISE 200"). \
      Do not include any other text, explanation, or commentary. Just the action.""";

  @Override
  public String buildPrompt(
      GameContext context, HandActionLog actionLog, List<ActionType> legalActions) {
    Objects.requireNonNull(context, "context");
    Objects.requireNonNull(legalActions, "legalActions");

    StringBuilder prompt = new StringBuilder();
    prompt.append(SYSTEM_PREAMBLE).append("\n\n");
    prompt.append("=== GAME STATE ===\n");
    prompt.append(context.toPromptFragment()).append("\n");

    if (actionLog != null && !actionLog.isEmpty()) {
      prompt.append("=== HAND ACTION HISTORY ===\n");
      appendActionHistory(prompt, actionLog);
      prompt.append("\n");
    }

    prompt.append("=== YOUR LEGAL ACTIONS ===\n");
    prompt.append(
        legalActions.stream()
            .map(ActionType::name)
            .collect(Collectors.joining(", ")));
    prompt.append("\n\n");

    prompt.append("What is your action? Respond with exactly one action");
    if (legalActions.contains(ActionType.RAISE)) {
      prompt.append(" (if RAISE, include amount like 'RAISE 200')");
    }
    prompt.append(":");

    return prompt.toString();
  }

  private void appendActionHistory(StringBuilder sb, HandActionLog log) {
    String currentPhase = null;
    for (ActionEntry entry : log.entries()) {
      if (!entry.phase().equals(currentPhase)) {
        currentPhase = entry.phase();
        sb.append("  --- ").append(formatPhase(currentPhase)).append(" ---\n");
      }
      sb.append("  ").append(entry.toLogString()).append("\n");
    }
  }

  private String formatPhase(String phase) {
    return switch (phase) {
      case "PRE_FLOP" -> "Pre-Flop";
      case "FLOP" -> "Flop";
      case "TURN" -> "Turn";
      case "RIVER" -> "River";
      default -> phase;
    };
  }
}
