package oogasalad.view.audio;

import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

/**
 * Covers {@link ButtonClickSound#install} path for an enabled primary click on a {@link Button}.
 */
@ExtendWith(ApplicationExtension.class)
class ButtonClickSoundUiTest {

  private Button button;

  @Start
  void start(Stage stage) {
    button = new Button("Tap");
    VBox root = new VBox(button);
    Scene scene = new Scene(root, 200, 120);
    ButtonClickSound.install(scene.getRoot());
    stage.setScene(scene);
    stage.show();
  }

  @Test
  void primaryClickOnEnabledButton_afterInstall_runsWithoutError(FxRobot robot) {
    robot.clickOn(button);
  }
}
