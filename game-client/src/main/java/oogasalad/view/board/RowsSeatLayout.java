package oogasalad.view.board;

import java.util.LinkedHashMap;
import javafx.geometry.Pos;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Default authored-game layout: shared header, shared zones, and pot stacked at the top; player
 * rows stacked below in turn order. Used for blackjack, UNO, war, go-fish, and any other game
 * declaring {@code tableLayout: "rows"} in its meta.
 *
 * @author Allen Yao
 * @author Andrew Li
 */
public final class RowsSeatLayout implements SeatLayoutStrategy {

  private static final double SHARED_INNER_SPACING = 8;
  private static final double PLAYER_ROW_SPACING = 12;

  @Override
  public void assemble(
      VBox root,
      Region sharedHeader,
      Region sharedZones,
      Region potDisplay,
      LinkedHashMap<String, Pane> playerRows,
      String viewerPlayerId) {
    VBox sharedArea = new VBox(SHARED_INNER_SPACING, sharedHeader, potDisplay, sharedZones);
    sharedArea.setAlignment(Pos.TOP_CENTER);

    VBox playerArea = new VBox(PLAYER_ROW_SPACING);
    playerArea.setAlignment(Pos.BOTTOM_CENTER);
    playerArea.getStyleClass().add("player-area");
    playerArea.getChildren().addAll(playerRows.values());

    Region spacer = new Region();
    VBox.setVgrow(spacer, Priority.ALWAYS);

    root.getChildren().addAll(sharedArea, spacer, playerArea);
  }
}
