package oogasalad.view.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.ResourceBundle;
import javafx.application.Platform;
import javafx.scene.control.Label;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.PoolDefinition;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PlainPoolDisplayTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }

  private static GameDefinition definitionWithPot() {
    return new GameDefinition(
        Map.of(),
        Map.of(),
        Map.of("table", new ZoneDefinition("table", null, Map.of(), "stack", false)),
        Map.of(),
        new PlayerDefinition(null, "Player", "human", 25),
        Map.of(),
        List.of(),
        Map.of(),
        Map.of(),
        null,
        null,
        Map.of(),
        null,
        Map.of("pot", new PoolDefinition("pot", 10)));
  }

  @Test
  void constructor_nullUiText_throws() {
    GameState state = new GameState(definitionWithPot(), List.of("P1"), new Random(1));
    assertThrows(NullPointerException.class, () -> new PlainPoolDisplay(state, null));
  }

  @Test
  void constructor_emptyPools_addsNoPoolBarChildren() {
    GameDefinition noPools =
        new GameDefinition(
            Map.of(),
            Map.of(),
            Map.of("table", new ZoneDefinition("table", null, Map.of(), "stack", false)),
            Map.of(),
            new PlayerDefinition(null, "Player", "human", 0),
            Map.of(),
            List.of(),
            Map.of(),
            Map.of(),
            null,
            null,
            Map.of(),
            null,
            Map.of());
    GameState state = new GameState(noPools, List.of("P1"), new Random(1));
    ResourceBundle bundle = ResourceBundle.getBundle("i18n.English");
    PlainPoolDisplay panel = new PlainPoolDisplay(state, bundle);
    assertTrue(panel.getChildren().isEmpty());
  }

  @Test
  void constructor_andRefresh_updateLabelText() {
    GameState state = new GameState(definitionWithPot(), List.of("P1"), new Random(1));
    ResourceBundle bundle = ResourceBundle.getBundle("i18n.English");
    PlainPoolDisplay panel = new PlainPoolDisplay(state, bundle);
    assertEquals(1, panel.getChildren().size());
    Label lbl = (Label) ((javafx.scene.layout.HBox) panel.getChildren().getFirst()).getChildren().getFirst();
    assertTrue(lbl.getText().contains("Pot"));
    assertTrue(lbl.getText().contains("$10"));

    state.setPoolValue("pot", 42);
    panel.refresh(state);
    assertTrue(lbl.getText().contains("$42"));
  }

  @Test
  void constructor_spanishBundle_localizesPotLabel() {
    GameState state = new GameState(definitionWithPot(), List.of("P1"), new Random(1));
    ResourceBundle bundle = ResourceBundle.getBundle("i18n.Spanish");
    PlainPoolDisplay panel = new PlainPoolDisplay(state, bundle);
    Label lbl = (Label) ((javafx.scene.layout.HBox) panel.getChildren().getFirst()).getChildren().getFirst();
    assertTrue(lbl.getText().contains("Bote"));
    assertTrue(lbl.getText().contains("$10"));
  }
}
