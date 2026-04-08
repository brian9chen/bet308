package oogasalad.model.player;

import static org.junit.jupiter.api.Assertions.assertEquals;

import oogasalad.model.api.GameStateView;
import org.junit.jupiter.api.Test;

class AIPlayerTest {

  @Test
  void determineAction_delegatesToStrategy() {
    AIPlayer player = new AIPlayer("bot", 100, view -> "HIT");
    assertEquals("HIT", player.determineAction(new EmptyView()));
  }

  private static final class EmptyView implements GameStateView {}
}
