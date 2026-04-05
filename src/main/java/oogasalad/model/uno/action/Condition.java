package oogasalad.model.uno.action;

/** Boolean predicate for whether a UNO action is legal. */
@FunctionalInterface
public interface Condition {

  boolean evaluate(EvaluationContext context);
}
