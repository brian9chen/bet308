package oogasalad.view.board.roundend;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import javafx.scene.image.Image;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

/**
 * Exercises {@link RoundEndPopupImageLoader} (package-private) for bundled popup assets.
 */
@ExtendWith(ApplicationExtension.class)
class RoundEndPopupImageLoaderTest {

  @Start
  void start(Stage stage) {
    stage.setTitle("RoundEndPopupImageLoaderTest");
  }

  @Test
  void load_knownBannerFromClasspath_returnsImage(FxRobot robot) {
    robot.interact(
        () -> {
          Image img = RoundEndPopupImageLoader.load("win.png");
          assertNotNull(img);
        });
  }

  @Test
  void load_missingFile_returnsNull(FxRobot robot) {
    robot.interact(
        () -> {
          Image img = RoundEndPopupImageLoader.load("no_such_popup_xyz.png");
          assertNull(img);
        });
  }
}
