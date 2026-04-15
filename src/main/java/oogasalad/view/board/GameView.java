package oogasalad.view.board;

import java.util.Objects;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;

/**
 * Root layout for one game session: table view in the center and the action panel along the bottom.
 *
 * @author Brian Chen
 */
public class GameView extends BorderPane {

  private static final double EDGE_PADDING = 12;
  /** Fixed width for the authored-game action rail on the right; table uses remaining width. */
  private static final double ACTION_SIDE_WIDTH = 400;
  private static final String STYLE_CLASS_GAME_VIEW = "game-view";

  private final Node tableView;
  private final Node actionPanel;

  /**
   * @param tableView   the table/board region; must not be null
   * @param actionPanel the player controls region; must not be null
   */
  public GameView(Node tableView, Node actionPanel) {
    this.tableView = Objects.requireNonNull(tableView, "tableView");
    this.actionPanel = Objects.requireNonNull(actionPanel, "actionPanel");

    ScrollPane actionScroll = new ScrollPane(this.actionPanel);
    actionScroll.setFitToWidth(true);
    actionScroll.setPrefWidth(ACTION_SIDE_WIDTH);
    actionScroll.setMinWidth(ACTION_SIDE_WIDTH);
    actionScroll.setMaxWidth(ACTION_SIDE_WIDTH);
    actionScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    actionScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
    actionScroll.getStyleClass().add("action-scroll");
    BorderPane.setAlignment(actionScroll, Pos.TOP_RIGHT);

//    ScrollPane tableScroll = new ScrollPane(this.tableView);
//    tableScroll.setFitToWidth(true);
//    tableScroll.setFitToHeight(true);
//    tableScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
//    tableScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
//    tableScroll.getStyleClass().add("table-scroll");
//
//    setCenter(tableScroll);
//    setBottom(actionScroll);

    setCenter(this.tableView);
    setRight(actionScroll);

    setPadding(new Insets(EDGE_PADDING));
    getStyleClass().add(STYLE_CLASS_GAME_VIEW);
  }

  public Node getTableView() {
    return tableView;
  }

  public Node getActionPanel() {
    return actionPanel;
  }
}
