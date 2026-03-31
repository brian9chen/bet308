package oogasalad.view.board;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import oogasalad.model.data.Hand;
import oogasalad.model.table.RulesTableState;

/**
 * Blackjack table layout: dealer band at the top (single HandView), vertical spacer, then one row
 * per seated player with a short status line (id, bet, chips) and a HandView.
 *
 * <p>This is intentionally blackjack-shaped: the dealer hole card is visual-only and assumed to be the
 * second dealt card (index 1) while it stays hidden. Poker or other genres would reuse HandView and
 * PileView inside a different layout (community cards, side pots, multiple betting streets)—either
 * by extending this class or by a separate table presenter that composes the same leaf views.
 *
 * <p>Views stay read-only relative to the model: pass the current RulesTableState into
 * refreshBlackjack after the engine mutates hands or balances.
 *
 * @author Brian Chen
 */
public class TableView extends VBox {

  private final double cardFitWidth;
  private final HandView dealerHandView;
  private final Map<String, HandView> playerHandViews;
  private final Map<String, Label> playerInfoLabels;

  /**
   * Builds the scene structure from the table's current seat list. Seat order is fixed for the
   * lifetime of this node; it should match the table you keep refreshing.
   *
   * @param table        source for seat ids; must not be null
   * @param cardFitWidth width for every HandView on the table
   */
  public TableView(RulesTableState table, double cardFitWidth) {
    super(16);
    Objects.requireNonNull(table, "table");
    this.cardFitWidth = cardFitWidth;
    this.playerHandViews = new LinkedHashMap<>();
    this.playerInfoLabels = new LinkedHashMap<>();

    setPadding(new Insets(20));
    setAlignment(Pos.TOP_CENTER);
    getStyleClass().add("table-view");

    VBox dealerColumn = new VBox(8);
    dealerColumn.setAlignment(Pos.TOP_CENTER);
    Label dealerTitle = new Label("Dealer");
    dealerTitle.getStyleClass().add("dealer-title");
    dealerHandView = new HandView(cardFitWidth);
    dealerColumn.getChildren().addAll(dealerTitle, dealerHandView);

    Region spacer = new Region();
    VBox.setVgrow(spacer, Priority.ALWAYS);

    VBox playerArea = new VBox(12);
    playerArea.setAlignment(Pos.BOTTOM_CENTER);
    playerArea.getStyleClass().add("player-area");
    for (String playerId : table.seatOrder()) {
      playerArea.getChildren().add(buildPlayerRow(playerId, table));
    }

    getChildren().addAll(dealerColumn, spacer, playerArea);
  }

  /**
   * Same as TableView(table, 72).
   */
  public TableView(RulesTableState table) {
    this(table, 72);
  }

  /**
   * Copies hand and chip snapshots from the table into the child HandViews and labels.
   *
   * @param table               current table state; must not be null
   * @param hideDealerHoleCard  when true and the dealer has at least two cards, only the second
   *                            card (hole) renders face down; all other dealer cards are face up
   */
  public void refreshBlackjack(RulesTableState table, boolean hideDealerHoleCard) {
    Objects.requireNonNull(table, "table");
    syncDealerHand(table.dealerHand(), hideDealerHoleCard);
    for (String playerId : table.seatOrder()) {
      HandView hv = playerHandViews.get(playerId);
      if (hv != null) {
        hv.setCards(table.playerHand(playerId).asUnmodifiableList());
      }
      Label info = playerInfoLabels.get(playerId);
      if (info != null) {
        info.setText(formatPlayerInfo(playerId, table));
      }
    }
  }

  private void syncDealerHand(Hand dealerHand, boolean hideHole) {
    dealerHandView.setCards(dealerHand.asUnmodifiableList());
    int n = dealerHand.size();
    for (int i = 0; i < n; i++) {
      boolean faceUp = !(hideHole && n >= 2 && i == 1);
      dealerHandView.setCardFaceUp(i, faceUp);
    }
  }

  private HBox buildPlayerRow(String playerId, RulesTableState table) {
    Label info = new Label(formatPlayerInfo(playerId, table));
    info.getStyleClass().add("player-table-info");
    playerInfoLabels.put(playerId, info);
    HandView hand = new HandView(cardFitWidth);
    playerHandViews.put(playerId, hand);
    HBox row = new HBox(16, info, hand);
    row.setAlignment(Pos.CENTER_LEFT);
    row.getStyleClass().add("player-table-row");
    return row;
  }

  private static String formatPlayerInfo(String playerId, RulesTableState table) {
    return playerId
        + "  ·  Bet: "
        + table.bet(playerId)
        + "  ·  Chips: "
        + table.balance(playerId);
  }

  public HandView getDealerHandView() {
    return dealerHandView;
  }

  public HandView getPlayerHandView(String playerId) {
    return playerHandViews.get(playerId);
  }

  public double getCardFitWidth() {
    return cardFitWidth;
  }
}
