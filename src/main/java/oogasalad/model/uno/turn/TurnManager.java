package oogasalad.model.uno.turn;

import java.util.List;

/** Owns clockwise (or reversed) seat order and current / next seat pointers. */
public interface TurnManager {

  List<String> getSeatOrder();

  void reverseSeatOrder();

  String getCurrentPlayer();

  /** Next player in current direction after the current seat. */
  String getNextPlayer();

  void setNextPlayer(String playerId);

  void setCurrentPlayer(String playerId);

  /**
   * Moves the current seat forward in play order. {@code steps == 1} is a normal turn; {@code steps
   * == 2} skips the next player (e.g. skip card).
   *
   * @param steps number of seats to advance, at least 1
   */
  void advanceClockwise(int steps);
}
