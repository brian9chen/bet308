package oogasalad.model.uno.action;

import oogasalad.model.rules.GameAction;
import oogasalad.model.table.UnoRulesTableState;

/** Applies a successful UNO action to {@link UnoRulesTableState}. */
@FunctionalInterface
public interface UnoActionEffect {

  void execute(UnoRulesTableState table, GameAction action);
}
