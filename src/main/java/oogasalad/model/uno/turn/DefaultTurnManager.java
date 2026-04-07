package oogasalad.model.uno.turn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Mutable default implementation; behavior to be completed in gameplay milestone. */
public final class DefaultTurnManager implements TurnManager {

  private final List<String> seatOrder;
  private int currentIndex;

  public DefaultTurnManager(List<String> seatOrder) {
    Objects.requireNonNull(seatOrder, "seatOrder");
    if (seatOrder.isEmpty()) {
      throw new IllegalArgumentException("seatOrder must not be empty");
    }
    this.seatOrder = new ArrayList<>(seatOrder);
    this.currentIndex = 0;
  }

  @Override
  public List<String> getSeatOrder() {
    return Collections.unmodifiableList(seatOrder);
  }

  @Override
  public void reverseSeatOrder() {
    String current = getCurrentPlayer();
    Collections.reverse(seatOrder);
    if (!seatOrder.isEmpty()) {
      currentIndex = seatOrder.indexOf(current);
      if (currentIndex < 0) {
        currentIndex = 0;
      }
    }
  }

  @Override
  public String getCurrentPlayer() {
    return seatOrder.get(currentIndex);
  }

  @Override
  public String getNextPlayer() {
    if (seatOrder.isEmpty()) {
      throw new IllegalStateException("no seats");
    }
    int next = (currentIndex + 1) % seatOrder.size();
    return seatOrder.get(next);
  }

  @Override
  public void setNextPlayer(String playerId) {
    Objects.requireNonNull(playerId, "playerId");
    int idx = seatOrder.indexOf(playerId);
    if (idx < 0) {
      throw new IllegalArgumentException("unknown player: " + playerId);
    }
    currentIndex = idx;
  }

  @Override
  public void setCurrentPlayer(String playerId) {
    setNextPlayer(playerId);
  }

  @Override
  public void advanceClockwise(int steps) {
    if (steps < 1) {
      throw new IllegalArgumentException("steps must be at least 1");
    }
    if (seatOrder.isEmpty()) {
      return;
    }
    int n = seatOrder.size();
    currentIndex = (currentIndex + steps) % n;
  }
}
