package oogasalad.view.board;

import java.util.Objects;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;
import oogasalad.view.controls.ActionPanel;

/**
 * Root layout for one game session: a game-specific table view in the center and the action panel
 * along the bottom. The table view must be a JavaFX Node that implements
 * {@link CardGameTableView}. Scoreboard or chrome can be added later (BorderPane top or right).
 *
 * @author Brian Chen
 */
public class GameView extends BorderPane {

  private static final double EDGE_PADDING = 12;
  private static final String STYLE_CLASS_GAME_VIEW = "game-view";

  private final Node tableViewNode;
  private final ActionPanel actionPanel;

  /**
   * @param tableViewNode a JavaFX Node that implements {@link CardGameTableView}; must not be null
   * @param actionPanel   must not be null
   */
  public GameView(Node tableViewNode, ActionPanel actionPanel) {
    this.tableViewNode = Objects.requireNonNull(tableViewNode, "tableViewNode");
    this.actionPanel = Objects.requireNonNull(actionPanel, "actionPanel");

    setCenter(this.tableViewNode);
    setBottom(this.actionPanel);
    setPadding(new Insets(EDGE_PADDING));
    getStyleClass().add(STYLE_CLASS_GAME_VIEW);
  }

  public Node getTableViewNode() {
    return tableViewNode;
  }

  public ActionPanel getActionPanel() {
    return actionPanel;
  }
}
