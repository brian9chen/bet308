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
 * Builds a structured natural-language prompt for an LLM to play Texas Hold'em poker.
 * Encodes the full hand history, current game state, and legal actions into a format
 * that guides the model toward outputting a single, parseable action keyword.
 *
 * @author Brian Chen
 */
public class PokerPromptBuilder implements PromptBuilder {

  private static final String SYSTEM_PREAMBLE = """
      You are an expert Texas Hold'em poker AI. You must analyze the game state and choose \
      the single best action.

      ## Decision Framework

      1. **Hand Strength**: Evaluate your hole cards and the board. Consider:
         - Pre-flop: Premium pairs (AA-TT), strong broadways (AK, AQ), suited connectors
         - Post-flop: Made hands (pairs, two-pair, sets, straights, flushes), draws \
      (flush draws = ~35% equity, open-ended straight draws = ~32%), and air (no pair, no draw)

      2. **Pot Odds & Bet Sizing**: Compare the cost to call vs. the pot size.
         - If pot is 100 and cost to call is 50, you're getting 3:1 (need ~25% equity to call)
         - Raise with strong hands or as a bluff with good blockers
         - If raising, size between 2x and 3x the current bet to match

      3. **Position & Action History**: Players acting later have more information.
         - Respect raises from early position (they tend to be strong)
         - Be more aggressive in late position
         - Look for patterns: a player who has been passive suddenly raising signals strength

      4. **Stack Depth**: Consider how much you and opponents have behind.
         - Short stacks (< 10 big blinds) should play push-or-fold
         - Deep stacks allow more speculative plays

      ## Response Format

      You MUST respond with EXACTLY ONE action from the legal actions list.
      - For fold, call, or check: respond with just the action word (lowercase)
      - For raise: respond with "raise <amount>" where <amount> is the total raise-to amount
      - Do NOT include any explanation, reasoning, or extra text. Just the action.""";

  @Override
  public String buildSystemMessage() {
    return SYSTEM_PREAMBLE;
  }

  @Override
  public String buildPrompt(
      GameContext context, HandActionLog actionLog, List<String> legalActions) {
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
    prompt.append(String.join(", ", legalActions));
    prompt.append("\n\n");

    prompt.append("What is your action? Respond with exactly one action");
    if (legalActions.contains("raise")) {
      prompt.append(" (if raise, include amount like 'raise 200')");
    }
    prompt.append(":");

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
