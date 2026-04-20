package oogasalad.model.authoring;

import java.util.Map;

/**
 * Declarative turn structure that replaces imperative while/forEach/if loops for common card game
 * patterns. The engine interprets this to manage turn order, direction, skip/penalty state, and
 * win/bust conditions automatically.
 *
 * @param order turn order strategy: "roundRobin", "sequential", or "none"
 * @param directionVariable if non-null, direction is stored in this variable and can be reversed
 * @param skipVariable if non-null, tracks whether the next player should be skipped
 * @param drawPenaltyVariable if non-null, tracks pending draw penalties
 * @param turnActions declared actions available to the active player on their turn
 * @param winCondition condition that ends the game with a winner
 * @param bustCondition condition that busts a player on their turn
 * @param dealerPhase if non-null, describes automated dealer behavior after player turns
 * @author Michael Lei
 */
public record TurnStructure(
    String order,
    String directionVariable,
    String skipVariable,
    String drawPenaltyVariable,
    Map<String, TurnAction> turnActions,
    WinCondition winCondition,
    BustCondition bustCondition,
    DealerPhase dealerPhase
) {

  /**
   * A single action a player can take on their turn.
   *
   * @param draw if non-null, draw cards as part of this action
   * @param moveTo if non-null, the played card moves to this zone
   * @param matchCondition if non-null, expression the played card must satisfy
   * @param triggerCardEffects whether playing this card triggers cardEffects
   * @param doubleBet whether this action doubles the current bet
   * @param endsTurn whether this action ends the player's turn
   */
  public record TurnAction(
      DrawSpec draw,
      String moveTo,
      String matchCondition,
      boolean triggerCardEffects,
      boolean doubleBet,
      boolean endsTurn
  ) {}

  /**
   * Specifies drawing cards from a zone.
   *
   * @param from source zone id
   * @param amount number of cards to draw (can be a variable reference like "$drawPenalty")
   * @param face "up" or "down"
   */
  public record DrawSpec(
      String from,
      String amount,
      String face
  ) {}

  /**
   * Condition that determines a game winner.
   *
   * @param type the condition type: "emptyHand", "highestScore", "compare"
   * @param params additional parameters for the condition
   */
  public record WinCondition(
      String type,
      Map<String, Object> params
  ) {}

  /**
   * Condition that busts a player (e.g. hand total exceeds threshold).
   *
   * @param expression boolean expression evaluated against the active player
   * @param result the result string to assign on bust (e.g. "BUST")
   */
  public record BustCondition(
      String expression,
      String result
  ) {}

  /**
   * Automated dealer behavior after player turns complete.
   *
   * @param revealAll whether to flip all dealer cards face-up
   * @param hitUntil expression — dealer draws until this condition is false
   * @param drawFrom zone to draw from
   * @param hand dealer's hand zone
   */
  public record DealerPhase(
      boolean revealAll,
      String hitUntil,
      String drawFrom,
      String hand
  ) {}
}
