package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * @author Brian Chen
 */
class AIDecisionResultTest {

  @Test
  void of_ActionOnly_ProducesEmptyActionData() {
    AIDecisionResult r = AIDecisionResult.of("call");
    assertEquals("call", r.action());
    assertTrue(r.actionData().isEmpty());
  }

  @Test
  void withData_ActionAndDataMap_StoresRaiseFields() {
    AIDecisionResult r = AIDecisionResult.withData("raise", Map.of("raiseAmount", 50));
    assertEquals("raise", r.action());
    assertEquals(50, r.actionData().get("raiseAmount"));
  }

  @Test
  void AIDecisionResult_NullActionDataMap_ExposesEmptyData() {
    AIDecisionResult r = new AIDecisionResult("check", null);
    assertTrue(r.actionData().isEmpty());
  }

  @Test
  void AIDecisionResult_NullAction_ThrowsNullPointer() {
    assertThrows(NullPointerException.class, () -> new AIDecisionResult(null, Map.of()));
  }
}
