package oogasalad.model.interpreter;

import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.runtime.GameState;

/**
 * Evaluates card-filter expressions using temporary card-context bindings.
 *
 * @author Allen Yao
 */
public final class CardFilterEvaluator {

  private CardFilterEvaluator() {}

  /**
   * Evaluates whether a card template satisfies the provided filter expression by temporarily
   * binding card context variables used by authored expressions.
   *
   * @param gameState game state holding interpreter variables
   * @param evaluator expression evaluator bound to the game state
   * @param cardTemplate card template under evaluation
   * @param filterExpression authored boolean filter expression
   * @return true when the expression evaluates to true for the provided card template
   */
  public static boolean matches(
      GameState gameState,
      ExpressionEvaluator evaluator,
      CardTemplate cardTemplate,
      String filterExpression) {
    Object oldSuit = gameState.getVariable("_cardSuit");
    Object oldRank = gameState.getVariable("_cardRank");
    Object oldColor = gameState.getVariable("_cardColor");
    try {
      gameState.setVariable("_cardSuit", cardTemplate.suit());
      gameState.setVariable("_cardRank", cardTemplate.rank());
      gameState.setVariable("_cardColor", cardTemplate.color());
      return evaluator.evaluateBoolean(filterExpression);
    } finally {
      gameState.setVariable("_cardSuit", oldSuit);
      gameState.setVariable("_cardRank", oldRank);
      gameState.setVariable("_cardColor", oldColor);
    }
  }
}
