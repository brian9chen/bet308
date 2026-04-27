package oogasalad.view.play;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import java.util.ResourceBundle;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import oogasalad.model.betting.ChipBettingState;
import oogasalad.model.engine.GameplaySession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

@ExtendWith(ApplicationExtension.class)
class GameSessionPresenterConstructionTest {

  private Stage stage;
  private ExecutorService exec;

  @Start
  void start(Stage stage) {
    this.stage = stage;
    stage.setScene(new Scene(new Pane(), 1, 1));
    stage.show();
    exec = Executors.newSingleThreadExecutor();
  }

  @AfterEach
  void tearDown() {
    if (exec != null) {
      exec.shutdownNow();
    }
  }

  @Test
  void constructor_nullSession_throwsNullPointerException() {
    ChipBettingState chips = new ChipBettingState();
    chips.reset();
    ResourceBundle ui = ResourceBundle.getBundle("i18n.English");
    Runnable onExit = () -> {};

    assertThrows(
        NullPointerException.class,
        () ->
            new GameSessionPresenter(
                null, "p1", "", chips, ui, stage, exec, onExit));
  }

  @Test
  void constructor_nullChipBetting_throwsNullPointerException() {
    GameplaySession session = mock(GameplaySession.class);
    ResourceBundle ui = ResourceBundle.getBundle("i18n.English");
    Runnable onExit = () -> {};

    assertThrows(
        NullPointerException.class,
        () ->
            new GameSessionPresenter(
                session, "p1", "", null, ui, stage, exec, onExit));
  }
}
