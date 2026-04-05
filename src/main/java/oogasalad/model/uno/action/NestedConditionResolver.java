package oogasalad.model.uno.action;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.uno.card.UNOCard;

/** Resolves nested {@link Operator} trees over {@link MatchCardUnitCondition} atoms. */
public final class NestedConditionResolver {

  /**
   * @param nestedConditions map from operator to atomic kinds (configuration layer)
   * @param played           card being played
   * @param top              visible discard top
   * @return whether the nested rule passes
   */
  public boolean resolve(
      Map<Operator, List<MatchCardUnitCondition>> nestedConditions,
      UNOCard played,
      UNOCard top) {
    Objects.requireNonNull(nestedConditions, "nestedConditions");
    Objects.requireNonNull(played, "played");
    Objects.requireNonNull(top, "top");
    throw new UnsupportedOperationException("TODO: dispatch operators and unit conditions");
  }
}
