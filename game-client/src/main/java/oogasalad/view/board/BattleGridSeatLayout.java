package oogasalad.view.board;

import java.util.LinkedHashMap;
import javafx.geometry.Pos;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Seat layout for the Pokémon-style battler: opponent seats stacked at the top, shared header
 * (turn indicator) and pot in the middle, the viewer's seat at the bottom. Mirrors the visual
 * convention of a head-to-head battle where the camera looks "across the table" at the opponent.
 *
 * @author Michael Lei
 */
public final class BattleGridSeatLayout implements SeatLayoutStrategy {

  private static final double GROUP_SPACING = 12;
  private static final double INNER_SPACING = 8;

  @Override
  public void assemble(
      VBox root,
      Region sharedHeader,
      Region sharedZones,
      Region potDisplay,
      LinkedHashMap<String, Pane> playerRows,
      String viewerPlayerId) {

    VBox opponentArea = new VBox(GROUP_SPACING);
    opponentArea.setAlignment(Pos.TOP_CENTER);
    opponentArea.getStyleClass().add("opponent-area");
    Pane viewerRow = null;
    for (var entry : playerRows.entrySet()) {
      if (entry.getKey().equals(viewerPlayerId)) {
        viewerRow = entry.getValue();
      } else {
        opponentArea.getChildren().add(entry.getValue());
      }
    }

    VBox sharedArea = new VBox(INNER_SPACING, sharedHeader, potDisplay, sharedZones);
    sharedArea.setAlignment(Pos.CENTER);

    VBox playerArea = new VBox(GROUP_SPACING);
    playerArea.setAlignment(Pos.BOTTOM_CENTER);
    playerArea.getStyleClass().add("player-area");
    if (viewerRow != null) {
      playerArea.getChildren().add(viewerRow);
    }

    Region spacer1 = new Region();
    Region spacer2 = new Region();
    VBox.setVgrow(spacer1, Priority.SOMETIMES);
    VBox.setVgrow(spacer2, Priority.SOMETIMES);

    root.getChildren().addAll(opponentArea, spacer1, sharedArea, spacer2, playerArea);
  }

  @Override
  public double opponentCardFitWidth(double viewerCardFitWidth) {
    return viewerCardFitWidth * 0.85;
  }
}
