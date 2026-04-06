package oogasalad.model.uno.turn;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class DefaultTurnManagerTest {

  @Test
  void advanceClockwise_oneStep_movesToNext() {
    DefaultTurnManager tm = new DefaultTurnManager(List.of("A", "B", "C"));
    assertEquals("A", tm.getCurrentPlayer());
    tm.advanceClockwise(1);
    assertEquals("B", tm.getCurrentPlayer());
  }

  @Test
  void advanceClockwise_twoSteps_skipsNextPlayer() {
    DefaultTurnManager tm = new DefaultTurnManager(List.of("A", "B", "C"));
    tm.advanceClockwise(2);
    assertEquals("C", tm.getCurrentPlayer());
  }

  @Test
  void reverseSeatOrder_keepsCurrentPlayer() {
    DefaultTurnManager tm = new DefaultTurnManager(List.of("A", "B", "C"));
    tm.setCurrentPlayer("B");
    tm.reverseSeatOrder();
    assertEquals("B", tm.getCurrentPlayer());
    assertEquals(List.of("C", "B", "A"), tm.getSeatOrder());
  }
}
