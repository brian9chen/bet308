package oogasalad.model.interpreter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * @author Lydia Jung
 */
class InterpreterEventTest {

  @Test
  void constructor_twoArgs_leavesPlayerAndActionsNull() {
    InterpreterEvent e =
        new InterpreterEvent(InterpreterEvent.Type.PHASE_STARTED, "deal");
    assertEquals(InterpreterEvent.Type.PHASE_STARTED, e.type());
    assertEquals("deal", e.detail());
    assertNull(e.playerId());
    assertNull(e.allowedActions());
  }

  @Test
  void constructor_threeArgs_leavesAllowedActionsNull() {
    InterpreterEvent e =
        new InterpreterEvent(InterpreterEvent.Type.AWAITING_ACTION, "bet", "P1");
    assertEquals("P1", e.playerId());
    assertNull(e.allowedActions());
  }

  @Test
  void constructor_fourArgs_preservesAllowedActions() {
    List<String> actions = List.of("fold", "call");
    InterpreterEvent e =
        new InterpreterEvent(
            InterpreterEvent.Type.AWAITING_ACTION, "turn", "P2", actions);
    assertEquals(actions, e.allowedActions());
  }

  @Test
  void type_valueOf_resolvesCanonicalNames() {
    assertEquals(InterpreterEvent.Type.GAME_OVER, InterpreterEvent.Type.valueOf("GAME_OVER"));
  }
}
