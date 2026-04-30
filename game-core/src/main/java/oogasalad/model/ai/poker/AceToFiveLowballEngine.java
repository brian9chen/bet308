package oogasalad.model.ai.poker;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import oogasalad.model.ai.AIDecisionEngine;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;

/**
 * Fallback AI for ace-to-five lowball draw. Lower unpaired hands are favored; paired hands are
 * treated conservatively.
 */
public class AceToFiveLowballEngine implements AIDecisionEngine {

  private static final Pattern CARD_LIST_PATTERN =
      Pattern.compile("Hole cards:\\s*(.+)", Pattern.CASE_INSENSITIVE);

  @Override
  public AIDecisionResult decideAction(
      GameContext context, HandActionLog actionLog, List<String> legalActions) {
    Objects.requireNonNull(context, "context");
    Objects.requireNonNull(legalActions, "legalActions");
    if (legalActions.isEmpty()) {
      throw new IllegalArgumentException("No legal actions available");
    }

    LowballHand hand = analyze(holeCards(context));
    if (hand.hasPair() && legalActions.contains("fold")) {
      return AIDecisionResult.of("fold");
    }
    if (!hand.hasPair() && hand.highCard() <= 7 && legalActions.contains("raise")) {
      return AIDecisionResult.of("raise");
    }
    if (!hand.hasPair() && hand.highCard() <= 8 && legalActions.contains("call")) {
      return AIDecisionResult.of("call");
    }
    if (legalActions.contains("check")) {
      return AIDecisionResult.of("check");
    }
    if (legalActions.contains("call")) {
      return AIDecisionResult.of("call");
    }
    if (legalActions.contains("fold")) {
      return AIDecisionResult.of("fold");
    }
    return AIDecisionResult.of(legalActions.getFirst());
  }

  private List<String> holeCards(GameContext context) {
    if (context instanceof PokerGameContext pokerContext) {
      return pokerContext.holeCards();
    }
    Matcher matcher = CARD_LIST_PATTERN.matcher(context.toPromptFragment());
    if (!matcher.find()) {
      return List.of();
    }
    String raw = matcher.group(1).split("\\R", 2)[0];
    String[] parts = raw.split(",\\s*");
    List<String> cards = new ArrayList<>();
    for (String part : parts) {
      String trimmed = part.trim();
      if (!trimmed.isEmpty()) {
        cards.add(trimmed);
      }
    }
    return cards;
  }

  private LowballHand analyze(List<String> cards) {
    List<Integer> ranks = new ArrayList<>();
    for (String card : cards) {
      ranks.add(rankValue(card));
    }
    boolean hasPair = ranks.stream().distinct().count() != ranks.size();
    int highCard = ranks.stream().mapToInt(Integer::intValue).max().orElse(Integer.MAX_VALUE);
    return new LowballHand(hasPair, highCard);
  }

  private int rankValue(String card) {
    if (card == null || card.isBlank()) {
      return Integer.MAX_VALUE;
    }
    String rank = card.split("\\s+of\\s+", 2)[0]
        .replace("[", "")
        .replace("]", "")
        .trim()
        .toLowerCase();
    return switch (rank) {
      case "ace" -> 1;
      case "jack" -> 11;
      case "queen" -> 12;
      case "king" -> 13;
      default -> {
        try {
          yield Integer.parseInt(rank);
        } catch (NumberFormatException e) {
          yield Integer.MAX_VALUE;
        }
      }
    };
  }

  private record LowballHand(boolean hasPair, int highCard) {
  }
}
