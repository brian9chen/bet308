package oogasalad.view.audio;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

@ExtendWith(ApplicationExtension.class)
class GameSoundEffectsTest {

  @Start
  void start(Stage stage) {
    stage.setScene(new Scene(new Pane(), 1, 1));
    stage.show();
  }

  @Test
  void whenDisabled_playMethodsDoNotThrow(FxRobot robot) {
    robot.interact(
        () -> {
          GameSoundEffects.setSoundEffectsEnabled(false);
          GameSoundEffects.playCard();
          GameSoundEffects.playWin();
          GameSoundEffects.playLose();
          GameSoundEffects.playButtonClick();
          assertFalse(GameSoundEffects.isSoundEffectsEnabled());
          GameSoundEffects.setSoundEffectsEnabled(true);
          assertTrue(GameSoundEffects.isSoundEffectsEnabled());
        });
  }
}
