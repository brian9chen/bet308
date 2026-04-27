package oogasalad.view.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import javafx.application.Platform;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SeatLayoutStrategiesTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  @Test
  void rowsLayout_assemble_placesSharedAreaSpacerAndAllPlayersInOrder() {
    VBox root = new VBox();
    Region sharedHeader = new Region();
    Region sharedZones = new Region();
    Region potDisplay = new Region();
    Pane p1 = new Pane();
    Pane p2 = new Pane();
    LinkedHashMap<String, Pane> playerRows = new LinkedHashMap<>();
    playerRows.put("p1", p1);
    playerRows.put("p2", p2);

    new RowsSeatLayout().assemble(root, sharedHeader, sharedZones, potDisplay, playerRows, "p1");

    assertEquals(3, root.getChildren().size());
    VBox sharedArea = (VBox) root.getChildren().get(0);
    Region spacer = (Region) root.getChildren().get(1);
    VBox playerArea = (VBox) root.getChildren().get(2);

    assertSame(sharedHeader, sharedArea.getChildren().get(0));
    assertSame(potDisplay, sharedArea.getChildren().get(1));
    assertSame(sharedZones, sharedArea.getChildren().get(2));
    assertEquals(Priority.ALWAYS, VBox.getVgrow(spacer));
    assertTrue(playerArea.getStyleClass().contains("player-area"));
    assertSame(p1, playerArea.getChildren().get(0));
    assertSame(p2, playerArea.getChildren().get(1));
  }

  @Test
  void pokerRingLayout_assemble_separatesViewerFromOpponents() {
    VBox root = new VBox();
    Region sharedHeader = new Region();
    Region sharedZones = new Region();
    Region potDisplay = new Region();
    Pane viewer = new Pane();
    Pane leftOpponent = new Pane();
    Pane rightOpponent = new Pane();
    LinkedHashMap<String, Pane> playerRows = new LinkedHashMap<>();
    playerRows.put("opponentLeft", leftOpponent);
    playerRows.put("viewer", viewer);
    playerRows.put("opponentRight", rightOpponent);

    PokerRingSeatLayout layout = new PokerRingSeatLayout();
    layout.assemble(root, sharedHeader, sharedZones, potDisplay, playerRows, "viewer");

    assertEquals(4, root.getChildren().size());
    FlowPane opponentArea = (FlowPane) root.getChildren().get(0);
    VBox center = (VBox) root.getChildren().get(1);
    Region spacer = (Region) root.getChildren().get(2);

    assertTrue(opponentArea.getStyleClass().contains("player-area"));
    assertSame(leftOpponent, opponentArea.getChildren().get(0));
    assertSame(rightOpponent, opponentArea.getChildren().get(1));
    assertSame(sharedHeader, center.getChildren().get(0));
    assertSame(sharedZones, center.getChildren().get(1));
    assertSame(potDisplay, center.getChildren().get(2));
    assertEquals(Priority.ALWAYS, VBox.getVgrow(spacer));
    assertSame(viewer, root.getChildren().get(3));
    assertEquals(48.0, layout.opponentCardFitWidth(120.0));
  }
}
