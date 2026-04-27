package oogasalad.model.interpreter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

  @Test
  void allTypes_canBeUsedInTwoArgConstructor() {
    for (InterpreterEvent.Type t : InterpreterEvent.Type.values()) {
      InterpreterEvent e = new InterpreterEvent(t, "d");
      assertEquals(t, e.type());
      assertEquals("d", e.detail());
    }
  }

  @Test
  void toString_containsTypeAndDetail() {
    InterpreterEvent e = new InterpreterEvent(InterpreterEvent.Type.ACTION_EXECUTED, "playCard");
    assertTrue(e.toString().contains("ACTION_EXECUTED"));
    assertTrue(e.toString().contains("playCard"));
  }

  @Test
  void record_equalsAndHashCode_byComponents() {
    List<String> actions = List.of("a", "b");
    InterpreterEvent a =
        new InterpreterEvent(InterpreterEvent.Type.STATE_CHANGED, "d", "p1", actions);
    InterpreterEvent same =
        new InterpreterEvent(InterpreterEvent.Type.STATE_CHANGED, "d", "p1", actions);
    InterpreterEvent otherDetail =
        new InterpreterEvent(InterpreterEvent.Type.STATE_CHANGED, "other", "p1", actions);
    assertEquals(a, same);
    assertEquals(a.hashCode(), same.hashCode());
    assertNotEquals(a, otherDetail);
  }
}
