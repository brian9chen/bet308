package oogasalad.view.board;

import oogasalad.model.table.RulesTableState;

/**
 * Common contract for game-specific table layouts (blackjack, poker, etc.). Each implementation
 * is a JavaFX Node (typically a VBox or Pane subclass) that knows how to render a
 * {@link RulesTableState} snapshot for its genre.
 *
 * @author Brian Chen
 */
public interface CardGameTableView {

  /**
   * Refreshes the visual state from the given table snapshot. Implementations extract whatever
   * they need (hands, bets, phase, community cards, etc.) from the table.
   *
   * @param table current table state; must not be null
   */
  void refresh(RulesTableState table);
}
