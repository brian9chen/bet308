package oogasalad.view.betting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ResourceBundle;
import oogasalad.model.betting.ChipBettingState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChipBettingFormatterTest {

  private ChipBettingState state;
  private ResourceBundle uiText;

  @BeforeEach
  void setUp() {
    state = new ChipBettingState();
    state.reset();
    uiText = ResourceBundle.getBundle("i18n.English");
  }

  @Test
  void formatChipBreakdown_whenEmpty_usesDashPlaceholder() {
    String s = ChipBettingFormatter.formatChipBreakdown(state, uiText);
    assertTrue(s.endsWith(" -"));
  }

  @Test
  void formatChipBreakdown_whenSelected_showsDenominationCounts() {
    state.updateChipState(200, 0);
    state.addPendingChip(100);
    state.addPendingChip(50);
    state.addPendingChip(50);
    state.addPendingChip(1);

    String s = ChipBettingFormatter.formatChipBreakdown(state, uiText);
    assertTrue(s.contains("100x1"));
    assertTrue(s.contains("50x2"));
    assertTrue(s.contains("1x1"));
  }

  @Test
  void formatInventoryLabel_includesAllDenominations() {
    state.updateChipState(162, 0);
    String s = ChipBettingFormatter.formatInventoryLabel(state, uiText);
    assertTrue(s.contains("100x"));
    assertTrue(s.contains("50x"));
    assertTrue(s.contains("10x"));
    assertTrue(s.contains("1x"));
  }

  @Test
  void formatFeltAmount_isFeltTotalValue() {
    state.updateChipState(200, 0);
    state.addPendingChip(100);
    state.addPendingChip(50);
    state.commitPendingToFeltAndClear();
    assertEquals("150", ChipBettingFormatter.formatFeltAmount(state));
  }
}

