package oogasalad.view.betting;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.scene.control.Label;
import javafx.util.Duration;

/**
 * JavaFX motion for chip tray interactions.
 *
 * @author Andrew Li
 */
public final class ChipBetAnimations {

  private static final int PLACE_START_OFFSET_Y = -14;
  private static final double PLACE_START_SCALE = 0.82;
  private static final int PLACE_ANIM_MS = 170;
  private static final int PULSE_ANIM_MS = 120;
  private static final double PULSE_PEAK_SCALE = 1.08;
  private static final int ERROR_SHAKE_MS = 70;
  private static final int ERROR_SHAKE_OFFSET = 4;

  private ChipBetAnimations() {}

  public static void animatePlacedChip(Label chip) {
    chip.setOpacity(0.0);
    chip.setTranslateY(PLACE_START_OFFSET_Y);
    chip.setScaleX(PLACE_START_SCALE);
    chip.setScaleY(PLACE_START_SCALE);

    FadeTransition fade = new FadeTransition(Duration.millis(PLACE_ANIM_MS), chip);
    fade.setFromValue(0.0);
    fade.setToValue(1.0);

    TranslateTransition drop = new TranslateTransition(Duration.millis(PLACE_ANIM_MS), chip);
    drop.setFromY(PLACE_START_OFFSET_Y);
    drop.setToY(0);

    ScaleTransition pop = new ScaleTransition(Duration.millis(PLACE_ANIM_MS), chip);
    pop.setFromX(PLACE_START_SCALE);
    pop.setFromY(PLACE_START_SCALE);
    pop.setToX(1.0);
    pop.setToY(1.0);

    new ParallelTransition(fade, drop, pop).play();
  }

  public static void animateBetAmountPulse(Label label) {
    ScaleTransition pulse = new ScaleTransition(Duration.millis(PULSE_ANIM_MS), label);
    pulse.setFromX(1.0);
    pulse.setFromY(1.0);
    pulse.setToX(PULSE_PEAK_SCALE);
    pulse.setToY(PULSE_PEAK_SCALE);
    pulse.setCycleCount(2);
    pulse.setAutoReverse(true);
    pulse.play();
  }

  public static void triggerBetErrorAnimation(Label betAmountLabel) {
    if (!betAmountLabel.getStyleClass().contains("field-error")) {
      betAmountLabel.getStyleClass().add("field-error");
    }
    TranslateTransition shake = new TranslateTransition(Duration.millis(ERROR_SHAKE_MS), betAmountLabel);
    shake.setFromX(-ERROR_SHAKE_OFFSET);
    shake.setToX(ERROR_SHAKE_OFFSET);
    shake.setCycleCount(4);
    shake.setAutoReverse(true);
    shake.play();
  }
}
