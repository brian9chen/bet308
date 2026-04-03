package oogasalad.view.board;

import java.util.Objects;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;

/**
 * Root layout for one game session: table view in the center and the action panel along the bottom.
 *
 * @author Brian Chen
 */
public class GameView extends BorderPane {

  private static final double EDGE_PADDING = 12;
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

    setCenter(this.tableView);
    setBottom(this.actionPanel);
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
