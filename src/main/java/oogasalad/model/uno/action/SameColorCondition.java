package oogasalad.model.uno.action;

import oogasalad.model.uno.card.UNOCard;

public final class SameColorCondition implements UnitCondition {

  @Override
  public boolean matches(UNOCard played, UNOCard topDiscard) {
    return false;
  }
}
