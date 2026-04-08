package oogasalad.model.rules.composable;

import java.util.Random;
import oogasalad.model.rules.GameTable;

/**
 * Policy for preparing and replenishing the draw source for a rules preset.
 *
 * @author Allen Yao
 */
public interface DealPolicy {

  void setupTable(GameTable state, Random random);

  default int minCardsForDeal(GameTable state) {
    return 0;
  }
}
