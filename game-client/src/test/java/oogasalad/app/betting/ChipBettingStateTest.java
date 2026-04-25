package oogasalad.app.betting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.ResourceBundle;
import oogasalad.model.betting.ChipBettingState;
import oogasalad.view.betting.ChipBettingFormatter;
import oogasalad.view.betting.ChipStyleResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChipBettingStateTest {

  private ChipBettingState model;
  private ResourceBundle uiText;

  @BeforeEach
  void setUp() {
    model = new ChipBettingState();
    uiText = ResourceBundle.getBundle("i18n.English");
  }

  @Test
  void reset_AfterBetState_ClearsPendingFeltAndCounters() {
    model.updateChipState(10_000, 0);
    model.addPendingChip(100);
    model.commitPendingToFeltAndClear();
    model.updateChipState(9_900, 100);

    model.reset();

    assertEquals(0, model.getChipCurrentBet());
    assertTrue(model.isPendingSelectionEmpty());
    assertFalse(model.hasNonZeroFeltTotal());
    assertEquals(0, model.getFeltCount(100));
  }

  @Test
  void updateChipState_EngineBetToZeroFromPositive_ClearsFelt() {
    model.updateChipState(50_000, 0);
    model.addPendingChip(100);
    model.commitPendingToFeltAndClear();
    assertTrue(model.hasNonZeroFeltTotal());

    model.updateChipState(49_900, 100);
    model.updateChipState(49_900, 0);

    assertFalse(model.hasNonZeroFeltTotal());
    assertEquals(0, model.getFeltCount(100));
  }

  @Test
  void updateChipState_ZeroBetNoTransition_KeepsFelt() {
    model.updateChipState(10_000, 0);
    model.addPendingChip(100);
    model.commitPendingToFeltAndClear();
    assertTrue(model.hasNonZeroFeltTotal());

    model.updateChipState(9_900, 0);

    assertTrue(model.hasNonZeroFeltTotal());
  }

  @Test
  void pendingChips_UndoThenClear_UpdatesBetTotal() {
    model.updateChipState(5_000, 0);
    model.addPendingChip(50);
    model.addPendingChip(10);
    assertEquals(60, model.getChipCurrentBet());

    model.undoLastPending();
    assertEquals(50, model.getChipCurrentBet());

    model.clearPendingChipSelection();
    assertEquals(0, model.getChipCurrentBet());
    assertTrue(model.isPendingSelectionEmpty());
  }

  @Test
  void commitPendingToFeltAndClear_TwoChips_ReturnsTotalAndUpdatesFelt() {
    model.updateChipState(5_000, 0);
    model.addPendingChip(100);
    model.addPendingChip(50);
    int total = model.commitPendingToFeltAndClear();
    assertEquals(150, total);
    assertEquals(0, model.getChipCurrentBet());
    assertTrue(model.hasNonZeroFeltTotal());
  }

  @Test
  void applyExchange_OneHundredForTwoFifties_AdjustsStacks() {
    model.updateChipState(5_000, 0);
    int before100 = model.getAvailableCount(100);
    int before50 = model.getAvailableCount(50);
    assertTrue(before100 > 0);
    model.applyExchange(100, 1, Map.of(50, 2));
    assertEquals(before100 - 1, model.getAvailableCount(100));
    assertEquals(before50 + 2, model.getAvailableCount(50));
  }

  @Test
  void chipToneClassForValue_HighAndJackpot_ReturnsCssClass() {
    assertEquals("chip-tone-high", ChipStyleResolver.chipToneClassForValue(25));
    assertEquals("chip-tone-jackpot", ChipStyleResolver.chipToneClassForValue(500));
  }

  @Test
  void formatChipBreakdown_NoSelection_ContainsDashPlaceholder() {
    String line = ChipBettingFormatter.formatChipBreakdown(model, uiText);
    assertTrue(line.contains("-"));
  }
}
