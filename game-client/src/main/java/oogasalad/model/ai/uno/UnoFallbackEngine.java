package oogasalad.model.ai.uno;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.ai.AIDecisionEngine;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.uno.UnoGameContext.HandCard;
import oogasalad.model.ai.uno.UnoGameContext.PlayableCard;

/**
 * Heuristic UNO AI that replaces the inline {@code findMatch}/{@code mostCommonSuit} JSON
 * expressions with proper Java logic. Used as the fallback when no LLM API key is available.
 *
 * <p>Strategy:
 * <ol>
 *   <li>Prefer non-Wild playable cards (action cards first, then number cards)</li>
 *   <li>Fall back to Wild cards only when no colored match exists</li>
 *   <li>For color choice, pick the color most represented in hand</li>
 *   <li>Draw if no card is playable</li>
 * </ol>
 *
 * @author Brian Chen
 */
public class UnoFallbackEngine implements AIDecisionEngine {

  private static final int ACTION_CARD_PRIORITY = 2;
  private static final int NUMBER_CARD_PRIORITY = 1;
  private static final int WILD_CARD_PRIORITY = 0;

  @Override
  public AIDecisionResult decideAction(
      GameContext context, HandActionLog actionLog, List<String> legalActions) {
    Objects.requireNonNull(context, "context");
    Objects.requireNonNull(legalActions, "legalActions");
    if (legalActions.isEmpty()) {
      throw new IllegalArgumentException("No legal actions available");
    }

    if (legalActions.contains("chooseColor") && context instanceof UnoGameContext uno) {
      return chooseColor(uno);
    }

    if (legalActions.contains("playCard") && context instanceof UnoGameContext uno) {
      List<PlayableCard> playable = uno.playableCards();
      if (!playable.isEmpty()) {
        PlayableCard best = pickBestCard(playable);
        return AIDecisionResult.withData("playCard", Map.of("cardId", best.instanceId()));
      }
    }

    if (legalActions.contains("drawCard")) {
      return AIDecisionResult.of("drawCard");
    }

    return AIDecisionResult.of(legalActions.getFirst());
  }

  private PlayableCard pickBestCard(List<PlayableCard> playable) {
    PlayableCard best = null;
    int bestPriority = -1;

    for (PlayableCard card : playable) {
      int priority = cardPriority(card);
      if (priority > bestPriority) {
        bestPriority = priority;
        best = card;
      }
    }
    return best;
  }

  private int cardPriority(PlayableCard card) {
    if ("Wild".equalsIgnoreCase(card.suit())) {
      return WILD_CARD_PRIORITY;
    }
    String rank = card.rank();
    if (isActionCard(rank)) {
      return ACTION_CARD_PRIORITY;
    }
    return NUMBER_CARD_PRIORITY;
  }

  private boolean isActionCard(String rank) {
    return "Skip".equalsIgnoreCase(rank)
        || "Reverse".equalsIgnoreCase(rank)
        || "DrawTwo".equalsIgnoreCase(rank);
  }

  private AIDecisionResult chooseColor(UnoGameContext uno) {
    Map<String, Integer> colorCounts = new HashMap<>();
    for (HandCard card : uno.hand()) {
      if (!"Wild".equalsIgnoreCase(card.suit())) {
        colorCounts.merge(card.suit(), 1, Integer::sum);
      }
    }

    String bestColor = "Red";
    int bestCount = 0;
    for (Map.Entry<String, Integer> entry : colorCounts.entrySet()) {
      if (entry.getValue() > bestCount) {
        bestCount = entry.getValue();
        bestColor = entry.getKey();
      }
    }

    return AIDecisionResult.withData("chooseColor", Map.of("chosenColor", bestColor));
  }
}
