package oogasalad.model.uno.turn;

import java.util.List;

/** Builds or adjusts the initial seat order for a UNO session. */
@FunctionalInterface
public interface TurnPolicy {

  /**
   * @param playerIds stable ids in join order or config order
   * @return play order (first element is first to act after deal, if applicable)
   */
  List<String> initialSeatOrder(List<String> playerIds);
}
