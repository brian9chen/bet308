package oogasalad.view.board.roundend;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import oogasalad.view.audio.GameSoundEffects;

/**
 * Table-area overlay for round outcomes with a small-to-large pop-out entrance (quint ease-out
 * for a smooth deceleration into full size). Which tokens are shown and how they map to art is
 * defined by RoundEndOutcomeCatalog (extend by registering new specs, not by editing switches
 * here).
 *
 * <p>Keeps the banner visible after a result until the player taps See Board, submits a rail
 * action (next round), or exits; it is not tied to roundResults being cleared in the engine.
 * Covers only the center stack in GameView so the action rail stays usable.
 *
 * @author Michael Setji
 */
public final class RoundEndOverlay extends StackPane implements TableRoundEndPopup {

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
  private final RoundEndOutcomeCatalog outcomeCatalog;
  private final Map<String, Image> imagesByToken;
  private final Region backdrop;
  private final ImageView bannerImage;
  private final Label textFallback;
  private final StackPane outcomeStack;
  private final VBox popupContent;
  private final Button seeBoardButton;
  private Runnable peekBoardDismissCallback;
  private Animation playing;
  /** Bumps when a new show or hide invalidates a deferred pop-in; avoids stale Platform.runLater. */
  private int popSeq;
  private boolean awaitingUserDismiss;

  /**
   * Same as two-argument constructor using RoundEndOutcomeCatalog.defaults().
   *
   * @param uiText bundle for labels and text fallback if images fail to load
   */
  public RoundEndOverlay(ResourceBundle uiText) {
    this(uiText, RoundEndOutcomeCatalog.defaults());
  }

  /**
   * @param uiText          bundle for labels and text fallback if images fail to load
   * @param outcomeCatalog  which engine tokens show popups and how they resolve; must not be null
   */
  public RoundEndOverlay(ResourceBundle uiText, RoundEndOutcomeCatalog outcomeCatalog) {
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.outcomeCatalog = Objects.requireNonNull(outcomeCatalog, "outcomeCatalog");
    getStyleClass().add("table-round-end-overlay");

    Map<String, Image> loaded = new HashMap<>();
    for (RoundEndOutcomeSpec spec : outcomeCatalog.specs()) {
      loaded.put(spec.engineToken(), RoundEndPopupImageLoader.load(spec.popupImageFileName()));
    }
    this.imagesByToken = Map.copyOf(loaded);

    backdrop = new Region();
    backdrop.getStyleClass().add("table-round-end-backdrop");
    backdrop.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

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

    seeBoardButton = new Button(labelForSeeBoard());
    seeBoardButton.setMnemonicParsing(false);
    seeBoardButton.getStyleClass().addAll("action-btn", "table-round-end-see-board");
    seeBoardButton.setOnAction(
        e -> {
          if (peekBoardDismissCallback != null) {
            peekBoardDismissCallback.run();
          } else {
            hide();
          }
        });

    popupContent = new VBox(16, outcomeStack, seeBoardButton);
    popupContent.setAlignment(Pos.CENTER);
    popupContent.getStyleClass().add("table-round-end-popup-content");

    getChildren().addAll(backdrop, popupContent);
    setAlignment(Pos.CENTER);

    hide();
  }

  private String labelForSeeBoard() {
    String key = "roundEnd.seeBoard";
    return uiText.containsKey(key) ? uiText.getString(key) : "See Board";
  }

  @Override
  public void setPeekBoardDismissCallback(Runnable onPeekBoardDismiss) {
    this.peekBoardDismissCallback = onPeekBoardDismiss;
  }

  /**
   * True while an outcome popup is showing and the player has not yet continued or exited via the
   * controller.
   */
  @Override
  public boolean isAwaitingUserDismiss() {
    return awaitingUserDismiss;
  }

  /**
   * Whether this overlay animates for the given engine round-result token (same catalog as
   * showResult).
   */
  @Override
  public boolean supportsResultToken(String engineToken) {
    return outcomeCatalog.isOverlayResult(engineToken);
  }

  /**
   * Shows an animated popup for tokens registered in the outcome catalog; hides for any other
   * value.
   *
   * @param result engine round result token from setResult
   */
  @Override
  public void showResult(String result) {
    if (!supportsResultToken(result)) {
      if (!awaitingUserDismiss) {
        hide();
      }
      return;
    }
    stopPlaying();
    final int mySeq = ++popSeq;
    awaitingUserDismiss = true;
    playPopupSoundForResult(result);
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
          popupContent.applyCss();
          popupContent.layout();

          backdrop.setOpacity(0);
          popupContent.setOpacity(0);
          popupContent.setScaleX(POP_FROM_SCALE);
          popupContent.setScaleY(POP_FROM_SCALE);

          FadeTransition fadeBackdrop = new FadeTransition(POP_DURATION, backdrop);
          fadeBackdrop.setFromValue(0);
          fadeBackdrop.setToValue(1);
          fadeBackdrop.setInterpolator(POP_EASE);

          FadeTransition fadeContent = new FadeTransition(POP_DURATION, popupContent);
          fadeContent.setFromValue(0);
          fadeContent.setToValue(1);
          fadeContent.setInterpolator(POP_EASE);

          ScaleTransition scalePop = new ScaleTransition(POP_DURATION, popupContent);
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

  private static void playPopupSoundForResult(String result) {
    if ("WIN".equals(result)) {
      GameSoundEffects.playWin();
    } else if ("LOSE".equals(result) || "BUST".equals(result) || "FOLD".equals(result)) {
      GameSoundEffects.playLose();
    }
  }

  private void applyOutcomeVisual(String result) {
    RoundEndOutcomeSpec spec =
        outcomeCatalog.spec(result).orElseThrow(() -> new IllegalStateException("missing spec"));
    Image pic = imagesByToken.get(result);

    if (pic != null && !pic.isError()) {
      bannerImage.setImage(pic);
      bannerImage.setVisible(true);
      bannerImage.setManaged(true);
      textFallback.setVisible(false);
      textFallback.setManaged(false);
      return;
    }
    String textKey = spec.messageBundleKey();
    String text = uiText.containsKey(textKey) ? uiText.getString(textKey) : result;
    textFallback.setText(text);
    textFallback.getStyleClass().removeAll(outcomeCatalog.bannerStyleClasses());
    textFallback.getStyleClass().add(spec.bannerStyleClass());
    textFallback.setVisible(true);
    textFallback.setManaged(true);
    bannerImage.setVisible(false);
    bannerImage.setManaged(false);
  }

  /** Hides the overlay after the player continues, exits, or the game scene is torn down. */
  @Override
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
