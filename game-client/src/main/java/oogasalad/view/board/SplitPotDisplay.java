package oogasalad.view.board;

import java.util.ResourceBundle;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;

/**
 * Poker-style pot display: a primary "main pot" label plus a secondary "bets this round" label
 * that hides when no per-street bets are outstanding. Used by {@link PokerRingSeatLayout}.
 *
 * @author Allen Yao
 * @author Andrew Li
 */
public final class SplitPotDisplay extends PotDisplay {

  private static final String STYLE_POT_LABEL = "pool-label";
  private static final String STYLE_POT_SUB = "poker-pot-sub";
  private static final String STYLE_POT_BLOCK = "poker-pot-block";

  private final Label potCommittedLabel;
  private final Label potRoundLabel;

  public SplitPotDisplay(GameState gameState, ResourceBundle uiText) {
    super(uiText);
    setSpacing(2);
    setAlignment(Pos.TOP_CENTER);
    getStyleClass().add(STYLE_POT_BLOCK);

    potCommittedLabel = new Label(uiText.getString("table.potCommitted") + ": $0");
    potCommittedLabel.getStyleClass().add(STYLE_POT_LABEL);
    potRoundLabel = new Label();
    potRoundLabel.getStyleClass().add(STYLE_POT_SUB);
    potRoundLabel.setVisible(false);
    potRoundLabel.setManaged(false);

    getChildren().addAll(potCommittedLabel, potRoundLabel);
  }

  @Override
  public void refresh(GameState gameState) {
    int poolTotal = 0;
    for (Integer v : gameState.pools().values()) {
      poolTotal += v;
    }
    int streetBets = 0;
    for (PlayerState ps : gameState.players().values()) {
      streetBets += ps.currentBet();
    }
    potCommittedLabel.setText(uiText.getString("table.potCommitted") + ": $" + poolTotal);
    if (streetBets > 0) {
      potRoundLabel.setText(uiText.getString("table.potThisRound") + ": $" + streetBets);
      potRoundLabel.setVisible(true);
      potRoundLabel.setManaged(true);
    } else {
      potRoundLabel.setVisible(false);
      potRoundLabel.setManaged(false);
    }
  }
}
