package oogasalad.model.uno.action;

import oogasalad.model.uno.card.UNOCard;

/** Single atomic matcher used by {@link NestedConditionResolver}. */
@FunctionalInterface
public interface UnitCondition {

  boolean matches(UNOCard played, UNOCard topDiscard);
}
