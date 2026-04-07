package oogasalad.view.animation;

import java.util.Objects;
import javafx.animation.TranslateTransition;
import javafx.geometry.Bounds;
import javafx.scene.layout.Pane;
import javafx.util.Duration;
import oogasalad.model.data.Card;
import oogasalad.view.card.CardView;

/**
 * Moves a {@link CardView} across a table overlay from one scene bounds to another (UNO draw/play
 * feedback).
 */
public final class UnoCardFlyAnimator {

  public static final Duration DEFAULT_DURATION = Duration.millis(420);

  private UnoCardFlyAnimator() {}

  /**
   * Animates a temporary card from {@code startScene} to {@code endScene} in {@code flyLayer}
   * coordinates, then removes the flyer and runs {@code onFinished}.
   */
  public static void fly(
      Pane flyLayer,
      Card card,
      boolean faceUp,
      double cardFitWidth,
      Bounds startScene,
      Bounds endScene,
      Duration duration,
      Runnable onFinished) {
    Objects.requireNonNull(flyLayer, "flyLayer");
    Objects.requireNonNull(card, "card");
    Objects.requireNonNull(startScene, "startScene");
    Objects.requireNonNull(endScene, "endScene");
    Objects.requireNonNull(duration, "duration");

    CardView flyer = new CardView(card, cardFitWidth);
    flyer.setFaceUp(faceUp);
    flyer.setMouseTransparent(true);
    flyLayer.getChildren().add(flyer);
    flyer.applyCss();
    flyer.layout();

    Bounds a = flyLayer.sceneToLocal(startScene);
    Bounds b = flyLayer.sceneToLocal(endScene);
    double w = flyer.getLayoutBounds().getWidth();
    double h = flyer.getLayoutBounds().getHeight();
    if (w <= 0 || h <= 0) {
      w = cardFitWidth;
      h = cardFitWidth * 1.4;
    }

    flyer.setLayoutX(a.getCenterX() - w / 2);
    flyer.setLayoutY(a.getCenterY() - h / 2);

    double dx = b.getCenterX() - a.getCenterX();
    double dy = b.getCenterY() - a.getCenterY();

    TranslateTransition move = new TranslateTransition(duration, flyer);
    move.setFromX(0);
    move.setFromY(0);
    move.setToX(dx);
    move.setToY(dy);
    move.setOnFinished(
        e -> {
          flyLayer.getChildren().remove(flyer);
          if (onFinished != null) {
            onFinished.run();
          }
        });
    move.play();
  }
}
