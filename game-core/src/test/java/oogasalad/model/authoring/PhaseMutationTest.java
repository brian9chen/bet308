package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PhaseMutationTest {

  @Test
  void getSteps_AnyPhase_StepsSameReferenceAsAccessors() {
    Phase p = new Phase(List.of());
    assertSame(p.getSteps(), p.steps());
  }

  @Test
  void setStep_ExistingIndex_ReplacesActionAtIndex() {
    Phase p =
        new Phase(
            new ArrayList<>(
                List.of(
                    new Step.Action("a", Map.of()),
                    new Step.Action("b", Map.of()))));
    Step replacement = new Step.Action("c", Map.of("x", 1));
    p.setStep(0, replacement);
    assertEquals("c", ((Step.Action) p.steps().get(0)).action());
  }

  @Test
  void removeStep_FirstOfTwo_OnlySecondStepRemains() {
    Phase p =
        new Phase(
            new ArrayList<>(
                List.of(
                    new Step.Action("a", Map.of()),
                    new Step.Action("b", Map.of()))));
    p.removeStep(0);
    assertEquals(1, p.steps().size());
    assertEquals("b", ((Step.Action) p.steps().get(0)).action());
  }

  @Test
  void equals_IdenticalStepContent_PhaseInstancesEqual() {
    Phase a = new Phase(List.of(new Step.Action("x", Map.of())));
    Phase b = new Phase(List.of(new Step.Action("x", Map.of())));
    assertEquals(a, b);
  }
}
