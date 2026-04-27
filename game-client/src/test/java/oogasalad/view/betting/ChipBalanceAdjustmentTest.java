package oogasalad.view.betting;

import oogasalad.view.betting.ChipBalanceAdjustment;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ChipBalanceAdjustmentTest {

  @Test
  void newBalanceAfterDelta_PositiveOrNegative_UpdatesByDelta() {
    assertEquals(150L, ChipBalanceAdjustment.newBalanceAfterDelta(100L, 50L));
    assertEquals(50L, ChipBalanceAdjustment.newBalanceAfterDelta(100L, -50L));
  }

  @Test
  void newBalanceAfterDelta_DeltaExceedsBalance_ClampsToZero() {
    assertEquals(0L, ChipBalanceAdjustment.newBalanceAfterDelta(30L, -100L));
  }

  @Test
  void newBalanceAfterDelta_ExceedsMaxChips_ClampsToCap() {
    long nearMax = ChipBalanceAdjustment.MAX_PLAY_MONEY_CHIPS - 10L;
    assertEquals(
        ChipBalanceAdjustment.MAX_PLAY_MONEY_CHIPS,
        ChipBalanceAdjustment.newBalanceAfterDelta(nearMax, 50L));
  }

  @Test
  void clampBalanceToPlayMoneyRange_BelowZeroOrAboveMax_ClampsToRange() {
    assertEquals(0L, ChipBalanceAdjustment.clampBalanceToPlayMoneyRange(-5L));
    assertEquals(100L, ChipBalanceAdjustment.clampBalanceToPlayMoneyRange(100L));
    assertEquals(
        ChipBalanceAdjustment.MAX_PLAY_MONEY_CHIPS,
        ChipBalanceAdjustment.clampBalanceToPlayMoneyRange(Long.MAX_VALUE));
  }
}
