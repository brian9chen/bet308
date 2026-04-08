package oogasalad.model.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class GameConfigTest {

  @Test
  void ratioToDouble_nullRatio_returnsOne() {
    assertEquals(1.0, GameConfig.ratioToDouble(null));
  }

  @Test
  void ratioToDouble_validRatio_returnsFraction() {
    assertEquals(1.5, GameConfig.ratioToDouble(new GameConfig.Ratio(3, 2)));
  }

  @Test
  void ratioToDouble_zeroDenominator_throwsIllegalArgumentException() {
    assertThrows(IllegalArgumentException.class, () -> GameConfig.ratioToDouble(new GameConfig.Ratio(1, 0)));
  }

}
