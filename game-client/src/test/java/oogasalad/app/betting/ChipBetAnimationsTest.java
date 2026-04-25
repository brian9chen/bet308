package oogasalad.app.betting;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

import oogasalad.view.betting.ChipBetAnimations;
import javafx.application.Platform;
import javafx.scene.control.Label;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testfx.util.WaitForAsyncUtils;

class ChipBetAnimationsTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }

  @Test
  void animatePlacedChip_LabelInput_CompletesWithoutException() {
    Label chip = new Label("10");
    assertDoesNotThrow(() -> ChipBetAnimations.animatePlacedChip(chip));
    WaitForAsyncUtils.waitForFxEvents();
  }

  @Test
  void animateBetAmountPulse_LabelInput_CompletesWithoutException() {
    Label label = new Label("0");
    assertDoesNotThrow(() -> ChipBetAnimations.animateBetAmountPulse(label));
    WaitForAsyncUtils.waitForFxEvents();
  }

  @Test
  void triggerBetErrorAnimation_BetField_AddsFieldErrorClass() {
    Label bet = new Label("0");
    ChipBetAnimations.triggerBetErrorAnimation(bet);
    WaitForAsyncUtils.waitForFxEvents();
    assertTrue(bet.getStyleClass().contains("field-error"));
  }
}
