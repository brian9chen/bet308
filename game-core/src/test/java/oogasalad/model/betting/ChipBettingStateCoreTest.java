package oogasalad.model.betting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Core-module coverage for ChipBettingState (game-client tests do not contribute to game-core
 * JaCoCo).
 */
class ChipBettingStateCoreTest {

  private ChipBettingState state;

  @BeforeEach
  void setUp() {
    state = new ChipBettingState();
  }

  @Test
  void reset_initializesZeroPendingAndFelt() {
    state.reset();
    assertTrue(state.isPendingSelectionEmpty());
    assertEquals(0, state.getChipCurrentBet());
    assertFalse(state.hasNonZeroFeltTotal());
    assertEquals(0, state.feltTotalValue());
    for (int d : ChipBettingState.DEFAULT_CHIP_DENOMINATIONS) {
      assertEquals(0, state.getPendingCount(d));
      assertEquals(0, state.getFeltCount(d));
    }
  }

  @Test
  void updateChipState_populatesAvailableDenominations() {
    state.updateChipState(200, 0);
    int chips =
        state.getAvailableCount(100)
            + state.getAvailableCount(50)
            + state.getAvailableCount(10)
            + state.getAvailableCount(1);
    assertTrue(chips > 0, "tray should contain at least one chip token");
  }

  @Test
  void addPendingChip_undo_and_clear_adjustTotals() {
    state.updateChipState(500, 0);
    state.addPendingChip(50);
    state.addPendingChip(10);
    assertEquals(60, state.getChipCurrentBet());
    state.undoLastPending();
    assertEquals(50, state.getChipCurrentBet());
    state.clearPendingChipSelection();
    assertEquals(0, state.getChipCurrentBet());
  }

  @Test
  void removePendingAt_dropsOneChipBySelectionIndex() {
    state.updateChipState(500, 0);
    state.addPendingChip(10);
    state.addPendingChip(50);
    state.addPendingChip(10);
    state.removePendingAt(1);
    assertEquals(2, state.selectedChipHistory().size());
    assertEquals(20, state.getChipCurrentBet());
    assertEquals(2, state.getPendingCount(10));
    assertEquals(0, state.getPendingCount(50));
  }

  @Test
  void commitPendingToFeltAndClear_movesCountsToFelt() {
    state.updateChipState(1000, 0);
    state.addPendingChip(100);
    state.addPendingChip(50);
    int committed = state.commitPendingToFeltAndClear();
    assertEquals(150, committed);
    assertEquals(1, state.getFeltCount(100));
    assertEquals(1, state.getFeltCount(50));
    assertTrue(state.hasNonZeroFeltTotal());
    assertEquals(150, state.feltTotalValue());
  }

  @Test
  void updateChipState_engineBetDropToZero_clearsFelt() {
    state.updateChipState(10_000, 0);
    state.addPendingChip(100);
    state.commitPendingToFeltAndClear();
    state.updateChipState(9900, 100);
    state.updateChipState(9900, 0);
    assertFalse(state.hasNonZeroFeltTotal());
  }

  @Test
  void hasAvailableChip_reflectsTrayCapacity() {
    state.updateChipState(5, 0);
    assertTrue(state.hasAvailableChip(1));
    state.addPendingChip(1);
    state.addPendingChip(1);
    state.addPendingChip(1);
    state.addPendingChip(1);
    state.addPendingChip(1);
    assertFalse(state.hasAvailableChip(1));
  }

  @Test
  void canOpenExchange_falseWhenPendingSelectionNonEmpty() {
    state.updateChipState(5000, 0);
    state.addPendingChip(10);
    assertFalse(state.canOpenExchange());
  }

  @Test
  void canOpenExchange_trueWhenTrayHasBreakableHighDenom() {
    state.updateChipState(5000, 0);
    assertTrue(state.canOpenExchange());
  }

  @Test
  void applyExchange_transfersBetweenDenominations() {
    state.updateChipState(5000, 0);
    int before100 = state.getAvailableCount(100);
    int before50 = state.getAvailableCount(50);
    state.applyExchange(100, 1, Map.of(50, 2));
    assertEquals(before100 - 1, state.getAvailableCount(100));
    assertEquals(before50 + 2, state.getAvailableCount(50));
  }

  @Test
  void selectedChipHistory_isUnmodifiable() {
    state.updateChipState(100, 0);
    state.addPendingChip(10);
    assertThrows(UnsupportedOperationException.class, () -> state.selectedChipHistory().clear());
  }

  @Test
  void updateChipState_whenBalanceShrinksBelowPendingSelection_clearsPending() {
    state.updateChipState(10_000, 0);
    state.addPendingChip(100);
    state.addPendingChip(100);
    state.addPendingChip(100);
    state.updateChipState(50, 0);
    assertTrue(state.isPendingSelectionEmpty());
    assertEquals(0, state.getChipCurrentBet());
  }
}
