package oogasalad.model.interpreter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.AiStrategy;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.TurnStructure;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.model.runtime.ZoneState;

/**
 * Executes declarative turn structures. Generates imperative steps on the fly from the
 * {@link TurnStructure} definition, handling turn order, card effects, AI decisions, win/bust
 * conditions, and the dealer phase.
 *
 * <p>This class is stateless relative to the game — all mutable state lives in {@link GameState}.
 * The engine calls methods here to determine what happens next, and the results are expressed as
 * mutations to the game state and signals back to the engine.
 *
 * @author Michael Lei
 */
public class TurnStructureExecutor {

  private final GameState state;
  private final ExpressionEvaluator evaluator;
  private final ActionExecutor actionExecutor;

  public TurnStructureExecutor(
      GameState state, ExpressionEvaluator evaluator, ActionExecutor actionExecutor) {
    this.state = state;
    this.evaluator = evaluator;
    this.actionExecutor = actionExecutor;
  }

  /**
   * Initializes turn structure variables at the start of a turn-based phase.
   */
  public void initializeTurnVariables(TurnStructure ts) {
    state.setVariable("turnIndex", 0);
    state.setVariable("gameOver", false);
    state.setVariable("winnerPlayer", "");
    if (ts.directionVariable() != null) {
      state.setVariable(ts.directionVariable(), 1);
    }
    if (ts.skipVariable() != null) {
      state.setVariable(ts.skipVariable(), false);
    }
    if (ts.drawPenaltyVariable() != null) {
      state.setVariable(ts.drawPenaltyVariable(), 0);
    }
  }

  /**
   * Determines the current player based on turnIndex.
   *
   * @return the current player's id
   */
  public String currentPlayerId() {
    List<String> order = state.turnOrder();
    if (order.isEmpty()) {
      return "";
    }
    Object idxObj = state.getVariable("turnIndex");
    int idx = idxObj instanceof Number n ? n.intValue() : 0;
    int n = order.size();
    int wrapped = ((idx % n) + n) % n;
    return order.get(wrapped);
  }

  /**
   * Checks if the game is over.
   */
  public boolean isGameOver() {
    Object val = state.getVariable("gameOver");
    return val instanceof Boolean b && b;
  }

  /**
   * Advances the turn index by the current direction.
   */
  public void advanceTurn(TurnStructure ts) {
    int direction = 1;
    if (ts.directionVariable() != null) {
      Object d = state.getVariable(ts.directionVariable());
      direction = d instanceof Number n ? n.intValue() : 1;
    }
    Object idxObj = state.getVariable("turnIndex");
    int idx = idxObj instanceof Number n ? n.intValue() : 0;
    state.setVariable("turnIndex", idx + direction);
  }

  /**
   * Checks and handles skip for the current player.
   *
   * @return true if the current player should be skipped
   */
  public boolean checkAndHandleSkip(TurnStructure ts) {
    if (ts.skipVariable() == null) {
      return false;
    }
    Object val = state.getVariable(ts.skipVariable());
    if (val instanceof Boolean b && b) {
      state.setVariable(ts.skipVariable(), false);
      advanceTurn(ts);
      return true;
    }
    return false;
  }

  /**
   * Checks and handles draw penalty for the current player, drawing from {@code "drawPile"} into
   * {@code "hand_" + playerId}. Retained for callers that follow the UNO zone-id convention.
   *
   * @return true if a penalty was applied (turn is consumed)
   */
  public boolean checkAndHandleDrawPenalty(TurnStructure ts, String playerId) {
    return checkAndHandleDrawPenalty(ts, "drawPile", "hand_" + playerId, true);
  }

  /**
   * Generalized variant of {@link #checkAndHandleDrawPenalty(TurnStructure, String)} that takes
   * explicit zone ids, so games that don't follow the UNO {@code hand_<playerId>} / {@code
   * drawPile} convention can still use the engine's auto-consumption helpers.
   *
   * <p>By default the current seat is advanced after paying a penalty (UNO-style: the penalized
   * player drew into their own hand and their action turn is consumed). When penalty cards are
   * redirected to another zone (e.g. {@code dealerHand} with no {@code {player}} placeholder),
   * callers should pass {@code advanceSeatAfterPenalty == false} so the active seat is not
   * skipped.
   *
   * @param ts turn-structure declaration (only {@code drawPenaltyVariable} and {@code
   *     directionVariable} are read here)
   * @param drawSourceZone runtime id of the zone to pull penalty cards from
   * @param handZone runtime id of the zone to deposit penalty cards into (typically the current
   *     player's hand)
   * @return true if a penalty was applied (turn is consumed)
   */
  public boolean checkAndHandleDrawPenalty(TurnStructure ts, String drawSourceZone,
      String handZone) {
    return checkAndHandleDrawPenalty(ts, drawSourceZone, handZone, true);
  }

  /**
   * Same as {@link #checkAndHandleDrawPenalty(TurnStructure, String, String)} with explicit control
   * over whether {@link #advanceTurn} runs after the penalty cards are dealt.
   */
  public boolean checkAndHandleDrawPenalty(TurnStructure ts, String drawSourceZone,
      String handZone, boolean advanceSeatAfterPenalty) {
    if (ts.drawPenaltyVariable() == null) {
      return false;
    }
    Object val = state.getVariable(ts.drawPenaltyVariable());
    int penalty = val instanceof Number n ? n.intValue() : 0;
    if (penalty <= 0) {
      return false;
    }
    ZoneState source = state.zone(drawSourceZone);
    ZoneState target = state.zone(handZone);
    for (int i = 0; i < penalty && !source.isEmpty(); i++) {
      CardInstance card = source.drawFromTop();
      card.setFaceUp(true);
      target.addToTop(card);
    }
    state.setVariable(ts.drawPenaltyVariable(), 0);
    if (advanceSeatAfterPenalty) {
      advanceTurn(ts);
    }
    return true;
  }

  /**
   * Returns the allowed actions for a human player on their turn.
   */
  public List<String> getAllowedActions(TurnStructure ts, String playerId) {
    if (ts.turnActions() == null) {
      return List.of();
    }
    List<String> actions = new ArrayList<>();
    String handZone = "hand_" + playerId;
    for (Map.Entry<String, TurnStructure.TurnAction> entry : ts.turnActions().entrySet()) {
      String actionName = entry.getKey();
      TurnStructure.TurnAction ta = entry.getValue();
      if (ta.matchCondition() != null) {
        // Check if the player has any matching card
        state.setVariable("_checkZone", handZone);
        if (!evaluator.evaluateBoolean(ta.matchCondition())) {
          continue;
        }
      }
      actions.add(actionName);
    }
    return actions;
  }

  /**
   * Builds action input metadata for a turn action (e.g., card selection for playCard).
   */
  public Map<String, Object> getActionInputs(TurnStructure ts, String playerId) {
    if (ts.turnActions() == null) {
      return null;
    }
    Map<String, Object> inputs = new LinkedHashMap<>();
    String handZone = "hand_" + playerId;
    for (Map.Entry<String, TurnStructure.TurnAction> entry : ts.turnActions().entrySet()) {
      String actionName = entry.getKey();
      TurnStructure.TurnAction ta = entry.getValue();
      if (ta.moveTo() != null) {
        // This action requires selecting a card from hand
        List<Map<String, Object>> inputList = new ArrayList<>();
        Map<String, Object> cardInput = new LinkedHashMap<>();
        cardInput.put("name", "cardId");
        cardInput.put("type", "card");
        cardInput.put("zone", handZone);
        cardInput.put("label", "Which card do you want to play?");
        if (ta.matchCondition() != null) {
          cardInput.put("filter", ta.matchCondition());
        }
        inputList.add(cardInput);
        inputs.put(actionName, inputList);
      }
    }
    return inputs.isEmpty() ? null : inputs;
  }

  /**
   * Executes a turn action chosen by a player.
   *
   * @return true if the turn should end after this action
   */
  public boolean executeTurnAction(
      TurnStructure ts, String actionName, String playerId, Map<String, Object> actionData) {
    TurnStructure.TurnAction ta = ts.turnActions().get(actionName);
    if (ta == null) {
      return false;
    }
    String handZone = "hand_" + playerId;

    // Move card if specified
    if (ta.moveTo() != null && actionData != null && actionData.containsKey("cardId")) {
      String cardId = String.valueOf(actionData.get("cardId"));
      ZoneState source = state.zone(handZone);
      ZoneState target = state.zone(ta.moveTo());
      CardInstance toMove = null;
      for (CardInstance ci : source.cards()) {
        if (ci.instanceId().equals(cardId) || ci.cardTypeId().equals(cardId)) {
          toMove = ci;
          break;
        }
      }
      if (toMove != null) {
        source.remove(toMove);
        toMove.setFaceUp(true);
        target.addToTop(toMove);
      }
    }

    // Double bet if specified
    if (ta.doubleBet()) {
      PlayerState ps = state.player(playerId);
      int additional = ps.currentBet();
      ps.addBalance(-additional);
      ps.setCurrentBet(ps.currentBet() + additional);
    }

    // Draw cards if specified
    if (ta.draw() != null) {
      actionExecutor.executeTurnDraw(ta.draw(), handZone);
    }

    // Trigger card effects if specified
    if (ta.triggerCardEffects() && ta.moveTo() != null) {
      actionExecutor.resolveCardEffects(ta.moveTo());
      // Update current color for suit-matching games
      ZoneState targetZone = state.zone(ta.moveTo());
      if (!targetZone.isEmpty()) {
        CardTemplate t = state.getCardTemplate(targetZone.peekTop().cardTypeId());
        if (t != null && !"Wild".equalsIgnoreCase(t.suit())) {
          state.setVariable("currentColor", t.suit());
        }
      }
    }

    // Check win condition
    if (ts.winCondition() != null) {
      checkWinCondition(ts.winCondition(), playerId, handZone);
    }

    // Check bust condition
    if (ts.bustCondition() != null) {
      checkBustCondition(ts.bustCondition(), playerId, handZone);
    }

    return ta.endsTurn();
  }

  /**
   * Decides and executes an AI turn action.
   *
   * @return action name that was chosen
   */
  public String executeAiTurn(TurnStructure ts, AiStrategy ai, String playerId) {
    if (ai == null) {
      // Default: first available action that ends turn
      for (Map.Entry<String, TurnStructure.TurnAction> entry : ts.turnActions().entrySet()) {
        if (entry.getValue().endsTurn()) {
          executeTurnAction(ts, entry.getKey(), playerId, Map.of());
          return entry.getKey();
        }
      }
      return "";
    }

    return switch (ai.type()) {
      case "thresholdHit" -> executeThresholdHitAi(ts, ai, playerId);
      case "priorityMatch" -> executePriorityMatchAi(ts, ai, playerId);
      case "handScoreThreshold" -> executeHandScoreThresholdAi(ts, ai, playerId);
      default -> executeDefaultAi(ts, playerId);
    };
  }

  private String executeThresholdHitAi(TurnStructure ts, AiStrategy ai, String playerId) {
    String handZone = "hand_" + playerId;
    String thresholdParam = ai.stringParam("standAt", "$params.dealerStandThreshold");
    int threshold;
    if (thresholdParam.startsWith("$params.")) {
      String paramName = thresholdParam.substring(8);
      Object val = state.getParam(paramName);
      threshold = val instanceof Number n ? n.intValue() : 17;
    } else {
      threshold = ai.intParam("standAt", 17);
    }

    int total = evaluator.computeHandTotal(handZone);
    if (total < threshold && ts.turnActions().containsKey("hit")) {
      executeTurnAction(ts, "hit", playerId, Map.of());
      return "hit";
    } else if (ts.turnActions().containsKey("stand")) {
      executeTurnAction(ts, "stand", playerId, Map.of());
      return "stand";
    }
    return "";
  }

  private String executePriorityMatchAi(TurnStructure ts, AiStrategy ai, String playerId) {
    String handZone = "hand_" + playerId;
    ZoneState hand = state.zone(handZone);

    // Try to find a playable card
    Object colorObj = state.getVariable("currentColor");
    String currentColor = colorObj != null ? String.valueOf(colorObj) : "";

    String discardPile = ai.stringParam("discardPile", "discardPile");
    ZoneState discard = state.zone(discardPile);
    String topRank = "";
    if (!discard.isEmpty()) {
      CardTemplate topTemplate = state.getCardTemplate(discard.peekTop().cardTypeId());
      if (topTemplate != null) {
        topRank = topTemplate.rank();
      }
    }

    // Priority: color match, then rank match, then wild
    CardInstance bestCard = null;
    for (CardInstance ci : hand.cards()) {
      CardTemplate t = state.getCardTemplate(ci.cardTypeId());
      if (t == null) {
        continue;
      }
      if (currentColor.equals(t.suit())) {
        bestCard = ci;
        break;
      }
    }
    if (bestCard == null) {
      for (CardInstance ci : hand.cards()) {
        CardTemplate t = state.getCardTemplate(ci.cardTypeId());
        if (t != null && topRank.equals(t.rank())) {
          bestCard = ci;
          break;
        }
      }
    }
    if (bestCard == null) {
      for (CardInstance ci : hand.cards()) {
        CardTemplate t = state.getCardTemplate(ci.cardTypeId());
        if (t != null && "Wild".equalsIgnoreCase(t.suit())) {
          bestCard = ci;
          break;
        }
      }
    }

    if (bestCard != null && ts.turnActions().containsKey("playCard")) {
      Map<String, Object> data = new LinkedHashMap<>();
      data.put("cardId", bestCard.instanceId());
      executeTurnAction(ts, "playCard", playerId, data);

      // Handle wild color choice
      CardTemplate played = state.getCardTemplate(bestCard.cardTypeId());
      if (played != null && "Wild".equalsIgnoreCase(played.suit())) {
        String chosenColor = evaluator.evaluate(
            "mostCommonSuit('" + handZone + "')").toString();
        state.setVariable("currentColor", chosenColor);
      }
      return "playCard";
    } else if (ts.turnActions().containsKey("drawCard")) {
      executeTurnAction(ts, "drawCard", playerId, Map.of());
      return "drawCard";
    }
    return "";
  }

  private String executeHandScoreThresholdAi(TurnStructure ts, AiStrategy ai, String playerId) {
    String handZone = "hand_" + playerId;
    int threshold = ai.intParam("foldBelow", 100000000);
    int handScore = (int) evaluator.evaluateNumber("pokerHand('" + handZone + "')");

    if (handScore < threshold && ts.turnActions().containsKey("fold")) {
      executeTurnAction(ts, "fold", playerId, Map.of());
      return "fold";
    } else if (ts.turnActions().containsKey("call")) {
      executeTurnAction(ts, "call", playerId, Map.of());
      return "call";
    }
    return "";
  }

  private String executeDefaultAi(TurnStructure ts, String playerId) {
    for (Map.Entry<String, TurnStructure.TurnAction> entry : ts.turnActions().entrySet()) {
      if (entry.getValue().endsTurn()) {
        executeTurnAction(ts, entry.getKey(), playerId, Map.of());
        return entry.getKey();
      }
    }
    return "";
  }

  /**
   * Executes the dealer phase: reveals cards and hits until condition met.
   */
  public void executeDealerPhase(TurnStructure.DealerPhase dp) {
    if (dp.revealAll()) {
      ZoneState dealerHand = state.zone(dp.hand());
      for (CardInstance ci : dealerHand.cards()) {
        ci.setFaceUp(true);
      }
    }
    if (dp.hitUntil() != null) {
      while (evaluator.evaluateBoolean(dp.hitUntil())) {
        ZoneState source = state.zone(dp.drawFrom());
        ZoneState hand = state.zone(dp.hand());
        if (source.isEmpty()) {
          break;
        }
        CardInstance card = source.drawFromTop();
        card.setFaceUp(true);
        hand.addToTop(card);
      }
    }
  }

  private void checkWinCondition(TurnStructure.WinCondition wc, String playerId, String handZone) {
    switch (wc.type()) {
      case "emptyHand" -> {
        if (state.zone(handZone).isEmpty()) {
          state.setVariable("gameOver", true);
          state.setVariable("winnerPlayer", playerId);
        }
      }
      default -> { /* extensible */ }
    }
  }

  private void checkBustCondition(
      TurnStructure.BustCondition bc, String playerId, String handZone) {
    // Interpolate player-specific variables
    String expr = bc.expression().replace("$hand", "'" + handZone + "'");
    if (evaluator.evaluateBoolean(expr)) {
      state.setRoundResult(playerId, bc.result());
    }
  }
}
