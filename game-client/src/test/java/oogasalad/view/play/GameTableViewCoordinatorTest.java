package oogasalad.view.play;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.ResourceBundle;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import oogasalad.model.engine.GameplaySession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

@ExtendWith(ApplicationExtension.class)
class GameTableViewCoordinatorTest {

  @Start
  void start(Stage stage) {
    stage.setScene(new Scene(new Pane(), 1, 1));
    stage.show();
  }

  @Test
  void buildNetworkTableHolder_addsWaitingLabelFromBundle() {
    GameplaySession session = mock(GameplaySession.class);
    ResourceBundle ui = ResourceBundle.getBundle("i18n.English");
    GameTableViewCoordinator coordinator = new GameTableViewCoordinator(session, ui, "player1");

    StackPane holder = coordinator.buildNetworkTableHolder();

    assertFalse(holder.getChildren().isEmpty());
    assertInstanceOf(Label.class, holder.getChildren().getFirst());
    Label wait = (Label) holder.getChildren().getFirst();
    assertFalse(wait.getText().isBlank());
    assertTrue(wait.getStyleClass().contains("splash-subtitle"));
  }
}
