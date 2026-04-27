package oogasalad.view.betting;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.application.Platform;
import javafx.scene.control.Label;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testfx.util.WaitForAsyncUtils;

/**
 * View-layer coverage for chip motion helpers (complements app-level smoke tests).
 */
class ChipBetAnimationsViewTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }

  @Test
  void triggerBetErrorAnimation_twice_addsFieldErrorOnce() {
    Label bet = new Label("0");
    ChipBetAnimations.triggerBetErrorAnimation(bet);
    ChipBetAnimations.triggerBetErrorAnimation(bet);
    WaitForAsyncUtils.waitForFxEvents();
    long errorTags = bet.getStyleClass().stream().filter("field-error"::equals).count();
    assertEquals(1, errorTags);
  }

  @Test
  void animatePlacedChip_setsInitialMotionStateBeforePlaying() {
    Label chip = new Label("25");
    ChipBetAnimations.animatePlacedChip(chip);
    assertEquals(0.0, chip.getOpacity());
    assertEquals(-14, chip.getTranslateY());
    assertTrue(chip.getScaleX() < 1.0);
    WaitForAsyncUtils.waitForFxEvents();
  }

  @Test
  void animateBetAmountPulse_doesNotThrow() {
    Label label = new Label("100");
    assertDoesNotThrow(() -> ChipBetAnimations.animateBetAmountPulse(label));
    WaitForAsyncUtils.waitForFxEvents();
  }
}
