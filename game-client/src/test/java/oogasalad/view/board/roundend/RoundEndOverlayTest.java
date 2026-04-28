package oogasalad.view.board.roundend;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.ResourceBundle;
import javafx.scene.Scene;
import javafx.scene.image.ImageView;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

@ExtendWith(ApplicationExtension.class)
class RoundEndOverlayTest {

  private final ResourceBundle uiText = ResourceBundle.getBundle("i18n.English");
  private Stage stage;

  @Start
  void start(Stage stage) {
    this.stage = stage;
    stage.show();
  }

  @Test
  void showResult_withMissingImage_usesTextFallbackAndAwaitsDismiss(FxRobot robot) {
    RoundEndOverlay overlay =
        new RoundEndOverlay(
            uiText,
            new RoundEndOutcomeCatalog(
                List.of(
                    new RoundEndOutcomeSpec(
                        "PUSH",
                        "push.png",
                        "outcome.push",
                        "table-round-end-push"))));

    robot.interact(() -> stage.setScene(new Scene(overlay, 500, 300)));
    robot.interact(() -> overlay.showResult("PUSH"));
    WaitForAsyncUtils.waitForFxEvents();

    assertTrue(overlay.supportsResultToken("PUSH"));
    assertTrue(overlay.isAwaitingUserDismiss());
    assertTrue(overlay.isVisible());
    assertFalse(overlay.isMouseTransparent());

    ImageView popupImage = (ImageView) overlay.lookup(".table-round-end-popup-image");
    assertTrue(popupImage.isVisible());

    robot.interact(() -> overlay.showResult("UNKNOWN"));
    WaitForAsyncUtils.waitForFxEvents();
    assertTrue(overlay.isVisible(), "unsupported tokens should not hide an awaiting-dismiss overlay");

    robot.interact(overlay::hide);
    assertFalse(overlay.isAwaitingUserDismiss());
    assertFalse(overlay.isVisible());
    assertTrue(overlay.isMouseTransparent());
  }

  @Test
  void showResult_unknownTokenWhenIdle_keepsOverlayHidden(FxRobot robot) {
    RoundEndOverlay overlay = new RoundEndOverlay(uiText);
    robot.interact(() -> stage.setScene(new Scene(overlay, 500, 300)));
    robot.interact(() -> overlay.showResult("UNKNOWN"));
    WaitForAsyncUtils.waitForFxEvents();

    assertFalse(overlay.supportsResultToken("UNKNOWN"));
    assertFalse(overlay.isAwaitingUserDismiss());
    assertFalse(overlay.isVisible());
  }

  @Test
  void showResult_overlayProvidesSeeBoardButtonToDismiss(FxRobot robot) {
    RoundEndOverlay overlay = new RoundEndOverlay(uiText);
    robot.interact(() -> stage.setScene(new Scene(overlay, 500, 300)));
    robot.interact(() -> overlay.showResult("WIN"));
    WaitForAsyncUtils.waitForFxEvents();

    assertTrue(overlay.isVisible());
    assertTrue(
        robot.lookup("See Board").queryAll().size() > 0,
        "Round-end overlay should provide a See Board button");

    robot.clickOn("See Board");
    WaitForAsyncUtils.waitForFxEvents();

    assertFalse(overlay.isAwaitingUserDismiss());
    assertFalse(overlay.isVisible());
    assertTrue(overlay.isMouseTransparent());
  }
}
