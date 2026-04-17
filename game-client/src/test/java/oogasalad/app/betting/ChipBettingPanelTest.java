package oogasalad.app.betting;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ChipBettingPanelTest {

  @Test
  void hasNumberInput_falseWhenEmpty() {
    assertFalse(ChipBettingPanel.hasNumberInput(List.of()));
  }

  @Test
  void hasNumberInput_falseWhenNoNumberType() {
    List<Map<String, Object>> inputs = List.of(
        Map.of("name", "x", "type", "card"),
        Map.of("name", "y", "type", "player"));
    assertFalse(ChipBettingPanel.hasNumberInput(inputs));
  }

  @Test
  void hasNumberInput_trueWhenNumberPresent() {
    List<Map<String, Object>> inputs = List.of(
        Map.of("name", "amount", "type", "number", "min", 1, "max", 100));
    assertTrue(ChipBettingPanel.hasNumberInput(inputs));
  }

  @Test
  void hasNumberInput_trueWhenMixedWithOtherTypes() {
    List<Map<String, Object>> inputs = List.of(
        Map.of("name", "pick", "type", "card"),
        Map.of("name", "bet", "type", "number"));
    assertTrue(ChipBettingPanel.hasNumberInput(inputs));
  }
}
