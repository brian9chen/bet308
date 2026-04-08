package oogasalad.model.rules.composable;

import oogasalad.model.rules.GameTable;

/**
 * Produces a resolved round outcome model from table state.
 *
 * @author Allen Yao
 */
public interface WinCondition {

  OutcomeModel evaluate(GameTable state);
}
