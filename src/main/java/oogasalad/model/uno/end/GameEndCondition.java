package oogasalad.model.uno.end;

/** Predicate: whether the UNO match should end. */
@FunctionalInterface
public interface GameEndCondition {

  boolean isGameOver(UnoReadOnlyView view);
}
