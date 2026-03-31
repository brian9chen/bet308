package oogasalad.view.board;

import java.util.Objects;
import javafx.geometry.Insets;
import javafx.scene.layout.BorderPane;
import oogasalad.view.controls.ActionPanel;

/**
 * Root layout for one game session: blackjack table in the center and the action panel along the
 * bottom. Controllers call refreshBlackjack on the table view and updateAvailableActions on the panel
 * when RulesTableState or legal actions change. Scoreboard or chrome can be added later (for example
 * BorderPane top or right).
 *
 * @author Brian Chen
 */
public class GameView extends BorderPane {

  private static final double EDGE_PADDING = 12;
  private static final String STYLE_CLASS_GAME_VIEW = "game-view";

  private final BlackJackTableView blackJackTableView;
  private final ActionPanel actionPanel;

  /**
   * @param blackJackTableView must not be null
   * @param actionPanel        must not be null
   */
  public GameView(BlackJackTableView blackJackTableView, ActionPanel actionPanel) {
    this.blackJackTableView = Objects.requireNonNull(blackJackTableView, "blackJackTableView");
    this.actionPanel = Objects.requireNonNull(actionPanel, "actionPanel");

    setCenter(this.blackJackTableView);
    setBottom(this.actionPanel);
    setPadding(new Insets(EDGE_PADDING));
    getStyleClass().add(STYLE_CLASS_GAME_VIEW);
  }

  public BlackJackTableView getBlackJackTableView() {
    return blackJackTableView;
  }

  public ActionPanel getActionPanel() {
    return actionPanel;
  }
}
