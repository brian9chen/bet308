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

  private ChipBetAnimations() {}

  public static void animatePlacedChip(Label chip) {
    chip.setOpacity(0.0);
    chip.setTranslateY(-14);
    chip.setScaleX(0.82);
    chip.setScaleY(0.82);

    FadeTransition fade = new FadeTransition(Duration.millis(170), chip);
    fade.setFromValue(0.0);
    fade.setToValue(1.0);

    TranslateTransition drop = new TranslateTransition(Duration.millis(170), chip);
    drop.setFromY(-14);
    drop.setToY(0);

    ScaleTransition pop = new ScaleTransition(Duration.millis(170), chip);
    pop.setFromX(0.82);
    pop.setFromY(0.82);
    pop.setToX(1.0);
    pop.setToY(1.0);

    new ParallelTransition(fade, drop, pop).play();
  }

  public static void animateBetAmountPulse(Label label) {
    ScaleTransition pulse = new ScaleTransition(Duration.millis(120), label);
    pulse.setFromX(1.0);
    pulse.setFromY(1.0);
    pulse.setToX(1.08);
    pulse.setToY(1.08);
    pulse.setCycleCount(2);
    pulse.setAutoReverse(true);
    pulse.play();
  }

  public static void triggerBetErrorAnimation(Label betAmountLabel) {
    if (!betAmountLabel.getStyleClass().contains("field-error")) {
      betAmountLabel.getStyleClass().add("field-error");
    }
    TranslateTransition shake = new TranslateTransition(Duration.millis(70), betAmountLabel);
    shake.setFromX(-4);
    shake.setToX(4);
    shake.setCycleCount(4);
    shake.setAutoReverse(true);
    shake.play();
  }
}
