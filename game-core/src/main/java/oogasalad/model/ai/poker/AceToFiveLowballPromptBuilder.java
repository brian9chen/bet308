package oogasalad.model.ai.poker;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.ActionEntry;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.llm.PromptBuilder;

/**
 * Builds LLM prompts for ace-to-five lowball draw poker.
 */
public class AceToFiveLowballPromptBuilder implements PromptBuilder {

  private static final String SYSTEM_PREAMBLE = """
      You are an expert Ace-to-Five Lowball poker AI. You must choose the single best legal action.

      Core rules:
      - The best low hand wins.
      - Aces are always low.
      - straights and flushes do not count against a hand.
      - Pairs, two pair, trips, full houses, and quads are bad because duplicates hurt your low.

      Strategy guidance:
      - Favor smooth low hands such as 7-lows and 8-lows.
      - Avoid continuing with paired or rough high-card hands unless the legal actions force it.
      - If raising is legal, reserve aggression for strong unpaired lows.

      Response format:
      - Respond with exactly one legal action.
      - For fold, call, or check: output only that lowercase action.
      - For raise: respond with "raise <amount>" where <amount> is the total raise-to amount.
      - Do not include explanation or extra text.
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
    prompt.append("Remember: best low hand wins.\n\n");

    if (actionLog != null && !actionLog.isEmpty()) {
      prompt.append("=== HAND ACTION HISTORY ===\n");
      appendActionHistory(prompt, context, actionLog);
      prompt.append("\n");
    }

    prompt.append("=== YOUR LEGAL ACTIONS ===\n");
    prompt.append(String.join(", ", legalActions)).append("\n\n");
    prompt.append("What is your action? Respond with exactly one action");
    if (legalActions.contains("raise")) {
      prompt.append(" (if raise, include amount like 'raise 120')");
    }
    prompt.append(":");
    return prompt.toString();
  }

  @Override
  public AIDecisionResult parseResponse(String response, List<String> legalActions) {
    if (response == null || response.isBlank()) {
      return null;
    }
    String cleaned = response.toLowerCase().trim();
    for (String legal : legalActions) {
      if (cleaned.contains(legal.toLowerCase())) {
        if ("raise".equalsIgnoreCase(legal)) {
          int amount = extractRaiseAmount(cleaned);
          if (amount > 0) {
            return AIDecisionResult.withData("raise", Map.of("raiseAmount", amount));
          }
        }
        return AIDecisionResult.of(legal);
      }
    }
    return null;
  }

  private void appendActionHistory(StringBuilder sb, GameContext context, HandActionLog log) {
    String currentPhase = null;
    for (ActionEntry entry : log.entries()) {
      if (!entry.phase().equals(currentPhase)) {
        currentPhase = entry.phase();
        sb.append("  --- ").append(currentPhase).append(" ---\n");
      }
      sb.append("  ").append(context.actionHistoryActorLabel(entry.playerId()))
          .append(" ").append(entry.action());
      if (entry.amount().isPresent()) {
        sb.append(" ").append(entry.amount().getAsInt());
      }
      sb.append("\n");
    }
  }

  private int extractRaiseAmount(String text) {
    int startIdx = text.indexOf("raise");
    if (startIdx < 0) {
      return 0;
    }
    startIdx += 5;
    StringBuilder digits = new StringBuilder();
    for (int i = startIdx; i < text.length(); i++) {
      char c = text.charAt(i);
      if (Character.isDigit(c)) {
        digits.append(c);
      } else if (!digits.isEmpty()) {
        break;
      }
    }
    try {
      return digits.isEmpty() ? 0 : Integer.parseInt(digits.toString());
    } catch (NumberFormatException e) {
      return 0;
    }
  }
}
