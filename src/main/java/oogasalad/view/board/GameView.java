package oogasalad.view.board;

import java.util.Objects;
import java.util.ResourceBundle;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import oogasalad.util.RulesTextLoader;
import oogasalad.view.controls.ActionPanel;
import oogasalad.view.dialog.GameRulesDialog;

/**
 * Root layout for one game session: a game-specific table view in the center and the action panel
 * along the bottom. Optional rules button when constructed with {@link RulesTextLoader}.
 *
 * @author Brian Chen
 * @author Lydia Jung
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

  public GameView(
      Node tableViewNode,
      ActionPanel actionPanel,
      Stage ownerStage,
      ResourceBundle uiText,
      String gameType,
      RulesTextLoader rulesLoader) {
    this(tableViewNode, actionPanel);
    Objects.requireNonNull(ownerStage, "ownerStage");
    Objects.requireNonNull(uiText, "uiText");
    Objects.requireNonNull(gameType, "gameType");
    Objects.requireNonNull(rulesLoader, "rulesLoader");

    Button rulesBtn = new Button(uiText.getString("rules.rulesButton"));
    rulesBtn.setOnAction(
        e -> GameRulesDialog.show(ownerStage, uiText, gameType, rulesLoader));

    Region spacer = new Region();
    HBox.setHgrow(spacer, Priority.ALWAYS);
    HBox topRow = new HBox(spacer, rulesBtn);
    topRow.setAlignment(Pos.CENTER_RIGHT);
    topRow.setPadding(new Insets(0, 0, 8, 0));
    setTop(topRow);
  }

  public Node getTableViewNode() {
    return tableViewNode;
  }

  public ActionPanel getActionPanel() {
    return actionPanel;
  }
}
