package oogasalad.model.rules.composable;

import java.util.function.Predicate;
import oogasalad.model.rules.GameTable;

/**
 * Shared turn-order helpers for seat-index based card games.
 *
 * @author Allen Yao
 */
public final class TurnOrderSupport {

  private TurnOrderSupport() {}

  public static int firstMatchingSeatIndex(GameTable state, Predicate<String> predicate) {
    for (int i = 0; i < state.seatOrder().size(); i++) {
      if (predicate.test(state.seatOrder().get(i))) {
        return i;
      }
    }
    return 0;
  }

  public static Integer nextMatchingSeatIndex(
      GameTable state, int fromExclusive, Predicate<String> predicate) {
    for (int i = fromExclusive + 1; i < state.seatOrder().size(); i++) {
      if (predicate.test(state.seatOrder().get(i))) {
        return i;
      }
    }
    return null;
  }
}
