package oogasalad.view.play;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ResourceBundle;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import oogasalad.model.engine.GameplaySession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

@ExtendWith(ApplicationExtension.class)
class GameActionInputCollectorTest {

  private Stage stage;

  @Start
  void start(Stage stage) {
    this.stage = stage;
    stage.setScene(new Scene(new Pane(), 1, 1));
    stage.show();
  }

  @Test
  void collectActionPayload_emptyInputs_returnsEmptyMap() {
    GameplaySession session = mock(GameplaySession.class);
    ResourceBundle ui = ResourceBundle.getBundle("i18n.English");
    GameActionInputCollector collector = new GameActionInputCollector(session, ui, stage);

    Optional<Map<String, Object>> out =
        collector.collectActionPayload("hit", List.of(), String::toUpperCase);

    assertTrue(out.isPresent());
    assertTrue(out.get().isEmpty());
  }

  @Test
  void collectActionPayload_unknownInputTypeWithNoChoices_mapsEmptyString() {
    GameplaySession session = mock(GameplaySession.class);
    ResourceBundle ui = ResourceBundle.getBundle("i18n.English");
    GameActionInputCollector collector = new GameActionInputCollector(session, ui, stage);

    List<Map<String, Object>> inputs =
        List.of(
            Map.of(
                "name", "extra",
                "type", "notARealInputKind",
                "label", "Extra"));

    Optional<Map<String, Object>> out =
        collector.collectActionPayload("custom", inputs, s -> "Title-" + s);

    assertTrue(out.isPresent());
    assertEquals("", out.get().get("extra"));
  }
}
