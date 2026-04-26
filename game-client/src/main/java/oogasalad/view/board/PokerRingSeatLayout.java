package oogasalad.view.board;

import java.util.LinkedHashMap;
import java.util.Map;
import javafx.geometry.Pos;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Poker-ring layout: opponents wrap into a band along the top, shared zones and pot sit in the
 * middle, the viewer's seat sits alone at the bottom. Used for any game declaring
 * {@code tableLayout: "poker_ring"} in its meta.
 *
 * @author Allen Yao
 * @author Andrew Li
 */
public final class PokerRingSeatLayout implements SeatLayoutStrategy {

  private static final double OPPONENT_ROW_HGAP = 16;
  private static final double OPPONENT_AREA_SPACING = 8;
  private static final double COMMUNITY_SPACING = 6;
  private static final double OPPONENT_CARD_FIT_WIDTH = 48;

  @Override
  public void assemble(
      VBox root,
      Region sharedHeader,
      Region sharedZones,
      Region potDisplay,
      LinkedHashMap<String, Pane> playerRows,
      String viewerPlayerId) {
    FlowPane opponentArea = new FlowPane(OPPONENT_ROW_HGAP, OPPONENT_AREA_SPACING);
    opponentArea.setAlignment(Pos.TOP_CENTER);
    opponentArea.getStyleClass().add("player-area");

    Pane viewerRow = null;
    for (Map.Entry<String, Pane> entry : playerRows.entrySet()) {
      Pane row = entry.getValue();
      if (entry.getKey().equals(viewerPlayerId)) {
        viewerRow = row;
      } else {
        opponentArea.getChildren().add(row);
      }
    }

    VBox center = new VBox(COMMUNITY_SPACING, sharedHeader, sharedZones, potDisplay);
    center.setAlignment(Pos.TOP_CENTER);

    Region spacer = new Region();
    VBox.setVgrow(spacer, Priority.ALWAYS);

    root.getChildren().addAll(opponentArea, center, spacer);
    if (viewerRow != null) {
      root.getChildren().add(viewerRow);
    }
  }

  @Override
  public double opponentCardFitWidth(double viewerCardFitWidth) {
    return OPPONENT_CARD_FIT_WIDTH;
  }
}
