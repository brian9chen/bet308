package oogasalad.view.board;

import static org.junit.jupiter.api.Assertions.assertFalse;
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

class SplitPotDisplayTest {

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
        Map.of("pot", new PoolDefinition("pot", 50)));
  }

  @Test
  void refresh_zeroStreetBets_hidesRoundRow() {
    GameState state = new GameState(definitionWithPot(), List.of("Alice"), new Random(1));
    ResourceBundle bundle = ResourceBundle.getBundle("i18n.English");
    SplitPotDisplay panel = new SplitPotDisplay(state, bundle);
    Label round = (Label) panel.getChildren().get(1);
    panel.refresh(state);
    assertFalse(round.isVisible());
    assertFalse(round.isManaged());
  }

  @Test
  void refresh_positiveStreetBets_showsRoundRow() {
    GameState state = new GameState(definitionWithPot(), List.of("Alice"), new Random(1));
    state.player("Alice").setCurrentBet(15);
    ResourceBundle bundle = ResourceBundle.getBundle("i18n.English");
    SplitPotDisplay panel = new SplitPotDisplay(state, bundle);
    panel.refresh(state);
    Label round = (Label) panel.getChildren().get(1);
    assertTrue(round.isVisible());
    assertTrue(round.isManaged());
    assertTrue(round.getText().contains("15"));
  }
}
