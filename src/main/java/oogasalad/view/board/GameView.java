package oogasalad.view.board;

import java.util.Objects;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/**
 * Root layout for one game session: table view in the center and a scrollable action panel on the
 * right.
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
  private final Node bottomRightControl;

  /**
   * @param tableView          the table/board region; must not be null
   * @param actionPanel        the player controls region; must not be null
   * @param bottomRightControl control anchored bottom-right; must not be null
   */
  public GameView(Node tableView, Node actionPanel, Node bottomRightControl) {
    this.tableView = Objects.requireNonNull(tableView, "tableView");
    this.actionPanel = Objects.requireNonNull(actionPanel, "actionPanel");
    this.bottomRightControl = Objects.requireNonNull(bottomRightControl, "bottomRightControl");

    ScrollPane actionScroll = new ScrollPane(this.actionPanel);
    actionScroll.setFitToWidth(true);
    actionScroll.setPrefWidth(ACTION_SIDE_WIDTH);
    actionScroll.setMinWidth(ACTION_SIDE_WIDTH);
    actionScroll.setMaxWidth(ACTION_SIDE_WIDTH);
    actionScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    actionScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
    actionScroll.getStyleClass().add("action-scroll");
    BorderPane.setAlignment(actionScroll, Pos.TOP_RIGHT);

    setCenter(this.tableView);
    setRight(actionScroll);
    setBottom(createBottomControlBar());

    setPadding(new Insets(EDGE_PADDING));
    getStyleClass().add(STYLE_CLASS_GAME_VIEW);
  }

  private HBox createBottomControlBar() {
    Region spacer = new Region();
    HBox.setHgrow(spacer, Priority.ALWAYS);

    HBox bottomBar = new HBox(spacer, bottomRightControl);
    bottomBar.setAlignment(Pos.CENTER_RIGHT);
    bottomBar.setPadding(new Insets(8, 0, 0, 0));
    return bottomBar;
  }

  public Node getTableView() {
    return tableView;
  }

  public Node getActionPanel() {
    return actionPanel;
  }

  public Node getBottomRightControl() {
    return bottomRightControl;
  }
}
