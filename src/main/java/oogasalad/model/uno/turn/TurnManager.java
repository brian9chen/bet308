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
}
