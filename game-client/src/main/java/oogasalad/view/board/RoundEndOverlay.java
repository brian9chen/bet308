package oogasalad.view.board;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.ResourceBundle;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import oogasalad.util.ResourcePaths;

/**
 * Table-area overlay for round outcomes (win, lose, push, bust, fold) with a small-to-large pop-out
 * entrance (quint ease-out for a smooth deceleration into full size).
 * SceneManager keeps this visible after a result until the player submits a rail action (next
 * round) or exits; it is not tied to roundResults being cleared in the engine.
 * Covers only the center stack in GameView so the action rail stays usable.
 */
public final class RoundEndOverlay extends StackPane {

  /** Long enough to read clearly; short enough that it still feels responsive. */
  private static final Duration POP_DURATION = Duration.millis(780);

  /**
   * Quint ease-out: one minus (one minus t) to the fifth power. Strong early motion, very soft
   * finish (smoother than cubic over the last part of the motion).
   */
  private static final Interpolator POP_EASE =
      new Interpolator() {
        @Override
        protected double curve(double t) {
          double u = 1.0 - t;
          return 1.0 - u * u * u * u * u;
        }
      };

  /** Tiny starting scale so the grow-in reads as an obvious pop. */
  private static final double POP_FROM_SCALE = 0.06;
  private static final double POPUP_IMAGE_FIT_WIDTH = 420;

  private final ResourceBundle uiText;
  private final Region backdrop;
  private final ImageView bannerImage;
  private final Label textFallback;
  private final StackPane outcomeStack;
  private final Image imageWin;
  private final Image imageLose;
  private final Image imagePush;
  private final Image imageBust;
  private final Image imageFold;
  private Animation playing;
  /** Bumps when a new show or hide invalidates a deferred pop-in; avoids stale Platform.runLater. */
  private int popSeq;
  private boolean awaitingUserDismiss;

  /**
   * @param uiText bundle for labels and text fallback if images fail to load
   */
  public RoundEndOverlay(ResourceBundle uiText) {
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    getStyleClass().add("table-round-end-overlay");

    backdrop = new Region();
    backdrop.getStyleClass().add("table-round-end-backdrop");
    backdrop.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

    imageWin = loadPopupImage("win.png");
    imageLose = loadPopupImage("lose.png");
    imagePush = loadPopupImage("push.png");
    imageBust = loadPopupImage("bust.png");
    imageFold = loadPopupImage("fold.png");

    bannerImage = new ImageView();
    bannerImage.setPreserveRatio(true);
    bannerImage.setSmooth(true);
    bannerImage.setFitWidth(POPUP_IMAGE_FIT_WIDTH);
    bannerImage.getStyleClass().add("table-round-end-popup-image");

    textFallback = new Label();
    textFallback.setMaxWidth(Double.MAX_VALUE);
    textFallback.getStyleClass().add("table-round-end-banner");
    textFallback.setVisible(false);
    textFallback.setManaged(false);

    outcomeStack = new StackPane(bannerImage, textFallback);
    outcomeStack.getStyleClass().add("table-round-end-popup-card");
    StackPane.setAlignment(bannerImage, Pos.CENTER);
    StackPane.setAlignment(textFallback, Pos.CENTER);

    getChildren().addAll(backdrop, outcomeStack);
    setAlignment(Pos.CENTER);

    hide();
  }

  /**
   * True while an outcome popup is showing and the player has not yet continued or exited via the
   * controller.
   */
  public boolean isAwaitingUserDismiss() {
    return awaitingUserDismiss;
  }

  /** Engine tokens that show the table round-end overlay art. */
  public static boolean isRoundEndOverlayResult(String result) {
    return "WIN".equals(result)
        || "LOSE".equals(result)
        || "PUSH".equals(result)
        || "BUST".equals(result)
        || "FOLD".equals(result);
  }

  private static Image loadPopupImage(String fileName) {
    URL url = RoundEndOverlay.class.getResource("/images/popups/" + fileName);
    if (url != null) {
      try (InputStream is = url.openStream()) {
        return new Image(is);
      } catch (IOException ignored) {
        return null;
      }
    }
    Path p = ResourcePaths.dataRoot().resolve("images/popups").resolve(fileName);
    if (Files.isRegularFile(p)) {
      try (InputStream is = Files.newInputStream(p)) {
        return new Image(is);
      } catch (IOException ignored) {
        return null;
      }
    }
    return null;
  }

  /**
   * Shows an animated popup for WIN, LOSE, PUSH, BUST, or FOLD; hides for any other value.
   *
   * @param result engine round result token from setResult
   */
  public void showResult(String result) {
    if (!isRoundEndOverlayResult(result)) {
      if (!awaitingUserDismiss) {
        hide();
      }
      return;
    }
    stopPlaying();
    final int mySeq = ++popSeq;
    awaitingUserDismiss = true;
    applyOutcomeVisual(result);

    setVisible(true);
    setMouseTransparent(false);

    /*
     * Start the transition after this pulse so layout has real bounds. Animating immediately
     * after setVisible(true) often runs while width/height are still 0, so scale and fade snap
     * to their end values with no visible motion.
     */
    Platform.runLater(
        () -> {
          if (mySeq != popSeq || !awaitingUserDismiss) {
            return;
          }
          outcomeStack.applyCss();
          outcomeStack.layout();

          backdrop.setOpacity(0);
          outcomeStack.setOpacity(0);
          outcomeStack.setScaleX(POP_FROM_SCALE);
          outcomeStack.setScaleY(POP_FROM_SCALE);

          FadeTransition fadeBackdrop = new FadeTransition(POP_DURATION, backdrop);
          fadeBackdrop.setFromValue(0);
          fadeBackdrop.setToValue(1);
          fadeBackdrop.setInterpolator(POP_EASE);

          FadeTransition fadeContent = new FadeTransition(POP_DURATION, outcomeStack);
          fadeContent.setFromValue(0);
          fadeContent.setToValue(1);
          fadeContent.setInterpolator(POP_EASE);

          ScaleTransition scalePop = new ScaleTransition(POP_DURATION, outcomeStack);
          scalePop.setFromX(POP_FROM_SCALE);
          scalePop.setFromY(POP_FROM_SCALE);
          scalePop.setToX(1.0);
          scalePop.setToY(1.0);
          scalePop.setInterpolator(POP_EASE);

          ParallelTransition pop = new ParallelTransition(fadeBackdrop, fadeContent, scalePop);
          playing = pop;
          pop.setOnFinished(
              e -> {
                if (mySeq == popSeq) {
                  playing = null;
                }
              });
          pop.play();
        });
  }

  private void applyOutcomeVisual(String result) {
    Image pic =
        switch (result) {
          case "WIN" -> imageWin;
          case "LOSE" -> imageLose;
          case "PUSH" -> imagePush;
          case "BUST" -> imageBust;
          case "FOLD" -> imageFold;
          default -> null;
        };
    String textKey =
        switch (result) {
          case "WIN" -> "outcome.win";
          case "LOSE" -> "outcome.lose";
          case "PUSH" -> "outcome.push";
          case "BUST" -> "outcome.bust";
          case "FOLD" -> "outcome.fold";
          default -> "outcome.lose";
        };
    String bannerStyle =
        switch (result) {
          case "WIN" -> "table-round-end-win";
          case "LOSE" -> "table-round-end-lose";
          case "PUSH" -> "table-round-end-push";
          case "BUST" -> "table-round-end-bust";
          case "FOLD" -> "table-round-end-fold";
          default -> "table-round-end-lose";
        };

    if (pic != null && !pic.isError()) {
      bannerImage.setImage(pic);
      bannerImage.setVisible(true);
      bannerImage.setManaged(true);
      textFallback.setVisible(false);
      textFallback.setManaged(false);
      return;
    }
    String text = uiText.containsKey(textKey) ? uiText.getString(textKey) : result;
    textFallback.setText(text);
    textFallback
        .getStyleClass()
        .removeAll(
            "table-round-end-win",
            "table-round-end-lose",
            "table-round-end-push",
            "table-round-end-bust",
            "table-round-end-fold");
    textFallback.getStyleClass().add(bannerStyle);
    textFallback.setVisible(true);
    textFallback.setManaged(true);
    bannerImage.setVisible(false);
    bannerImage.setManaged(false);
  }

  /** Hides the overlay after the player continues, exits, or the game scene is torn down. */
  public void hide() {
    stopPlaying();
    popSeq++;
    awaitingUserDismiss = false;
    setVisible(false);
    setMouseTransparent(true);
  }

  private void stopPlaying() {
    if (playing != null) {
      playing.stop();
      playing = null;
    }
  }
}
