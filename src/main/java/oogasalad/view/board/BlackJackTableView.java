package oogasalad.view.board;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.Set;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.RoundResult;
import oogasalad.model.table.RulesTableState;

/**
 * Blackjack table layout: dealer band at the top (single HandView), vertical spacer, then one row
 * per seated player with a short status line (id, bet, chips) and a HandView.
 *
 * <p>This is intentionally blackjack-shaped: the dealer hole card is visual-only and assumed to be the
 * second dealt card (hole index) while it stays hidden. Poker or other genres would reuse HandView and
 * PileView inside a different layout (community cards, side pots, multiple betting streets)—either
 * by extending this class or by a separate table presenter that composes the same leaf views.
 *
 * <p>Views stay read-only relative to the model: pass the current RulesTableState into
 * refreshBlackjack after the engine mutates hands or balances.
 *
 * @author Brian Chen, Allen Yao
 */
public class BlackJackTableView extends VBox implements CardGameTableView {

  private static final double ROOT_VERTICAL_SPACING = 16;
  private static final double ROOT_PADDING = 20;
  private static final double DEALER_COLUMN_SPACING = 8;
  private static final double PLAYER_AREA_VERTICAL_SPACING = 12;
  private static final double PLAYER_ROW_HORIZONTAL_SPACING = 16;
  private static final double DEFAULT_CARD_FIT_WIDTH = 72;
  private static final int DEALER_HOLE_CARD_INDEX = 1;
  private static final int MIN_DEALER_CARDS_TO_HIDE_HOLE = 2;
  private static final String DEFAULT_UI_BUNDLE = "i18n.English";
  private static final Set<GamePhase> DEALER_VISIBLE_PHASES =
      Set.of(GamePhase.DEALER, GamePhase.RESOLUTION, GamePhase.ROUND_COMPLETE);

  /** Child index of the player-area VBox: dealer column, spacer, then player rows. */
  public static final int ROOT_CHILD_INDEX_PLAYER_AREA = 2;

  private static final String STYLE_CLASS_BLACKJACK_TABLE = "blackjack-table-view";
  private static final String STYLE_CLASS_TABLE_ALIAS = "table-view";
  private static final String STYLE_CLASS_DEALER_TITLE = "dealer-title";
  private static final String STYLE_CLASS_PLAYER_AREA = "player-area";
  private static final String STYLE_CLASS_PLAYER_INFO = "player-table-info";
  private static final String STYLE_CLASS_PLAYER_ROW = "player-table-row";
  private static final String STYLE_CLASS_RESULT_LABEL = "round-result-label";

  private final double cardFitWidth;
  private final HandView dealerHandView;
  private final Map<String, HandView> playerHandViews;
  private final Map<String, Label> playerInfoLabels;
  private final Map<String, Label> playerResultLabels;
  private final ResourceBundle uiText;

  /**
   * Builds the scene structure from the table's current seat list. Seat order is fixed for the
   * lifetime of this node; it should match the table you keep refreshing.
   *
   * @param table        source for seat ids; must not be null
   * @param cardFitWidth width for every HandView on the table
   */
  public BlackJackTableView(RulesTableState table, double cardFitWidth) {
    this(table, cardFitWidth, ResourceBundle.getBundle(DEFAULT_UI_BUNDLE));
  }

  /**
   * Builds the scene structure from the table's current seat list with localized text.
   *
   * @param table source for seat ids; must not be null
   * @param cardFitWidth width for every HandView on the table
   * @param uiText resource bundle for visible table text
   */
  public BlackJackTableView(RulesTableState table, double cardFitWidth, ResourceBundle uiText) {
    super(ROOT_VERTICAL_SPACING);
    Objects.requireNonNull(table, "table");
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.cardFitWidth = cardFitWidth;
    this.playerHandViews = new LinkedHashMap<>();
    this.playerInfoLabels = new LinkedHashMap<>();
    this.playerResultLabels = new LinkedHashMap<>();

    setPadding(new Insets(ROOT_PADDING));
    setAlignment(Pos.TOP_CENTER);
    getStyleClass().addAll(STYLE_CLASS_BLACKJACK_TABLE, STYLE_CLASS_TABLE_ALIAS);

    VBox dealerColumn = new VBox(DEALER_COLUMN_SPACING);
    dealerColumn.setAlignment(Pos.TOP_CENTER);
    Label dealerTitle = new Label(this.uiText.getString("table.dealer"));
    dealerTitle.getStyleClass().add(STYLE_CLASS_DEALER_TITLE);
    dealerHandView = new HandView(cardFitWidth);
    dealerColumn.getChildren().addAll(dealerTitle, dealerHandView);

    Region spacer = new Region();
    VBox.setVgrow(spacer, Priority.ALWAYS);

    VBox playerArea = new VBox(PLAYER_AREA_VERTICAL_SPACING);
    playerArea.setAlignment(Pos.BOTTOM_CENTER);
    playerArea.getStyleClass().add(STYLE_CLASS_PLAYER_AREA);
    for (String playerId : table.seatOrder()) {
      playerArea.getChildren().add(buildPlayerRow(playerId, table));
    }

    getChildren().addAll(dealerColumn, spacer, playerArea);
  }

  /**
   * Same as BlackJackTableView(table, default card width).
   */
  public BlackJackTableView(RulesTableState table) {
    this(table, DEFAULT_CARD_FIT_WIDTH);
  }

  @Override
  public void refresh(RulesTableState table) {
    boolean hideDealerHoleCard = !DEALER_VISIBLE_PHASES.contains(table.phase());
    refreshBlackjack(table, hideDealerHoleCard);
  }

  /**
   * Copies hand and chip snapshots from the table into the child HandViews and labels.
   *
   * @param table               current table state; must not be null
   * @param hideDealerHoleCard  when true and the dealer has at least two cards, only the hole card
   *                            renders face down; all other dealer cards are face up
   */
  public void refreshBlackjack(RulesTableState table, boolean hideDealerHoleCard) {
    Objects.requireNonNull(table, "table");
    syncDealerHand(table.dealerHand(), hideDealerHoleCard);
    Map<String, RoundResult> results = table.roundResults();
    for (String playerId : table.seatOrder()) {
      HandView hv = playerHandViews.get(playerId);
      if (hv != null) {
        hv.setCards(table.playerHand(playerId).asUnmodifiableList());
      }
      Label info = playerInfoLabels.get(playerId);
      if (info != null) {
        info.setText(formatPlayerInfo(playerId, table));
      }
      Label resultLabel = playerResultLabels.get(playerId);
      if (resultLabel != null) {
        RoundResult result = results.get(playerId);
        updateResultLabel(resultLabel, result);
      }
    }
  }

  private void syncDealerHand(Hand dealerHand, boolean hideHole) {
    dealerHandView.setCards(dealerHand.asUnmodifiableList());
    int n = dealerHand.size();
    for (int i = 0; i < n; i++) {
      boolean faceUp =
          !(hideHole && n >= MIN_DEALER_CARDS_TO_HIDE_HOLE && i == DEALER_HOLE_CARD_INDEX);
      dealerHandView.setCardFaceUp(i, faceUp);
    }
  }

  private HBox buildPlayerRow(String playerId, RulesTableState table) {
    Label info = new Label(formatPlayerInfo(playerId, table));
    info.getStyleClass().add(STYLE_CLASS_PLAYER_INFO);
    playerInfoLabels.put(playerId, info);

    Label resultLabel = new Label();
    resultLabel.getStyleClass().add(STYLE_CLASS_RESULT_LABEL);
    resultLabel.setVisible(false);
    resultLabel.setManaged(false);
    playerResultLabels.put(playerId, resultLabel);

    HandView hand = new HandView(cardFitWidth);
    playerHandViews.put(playerId, hand);
    HBox row = new HBox(PLAYER_ROW_HORIZONTAL_SPACING, info, hand, resultLabel);
    row.setAlignment(Pos.CENTER_LEFT);
    row.getStyleClass().add(STYLE_CLASS_PLAYER_ROW);
    return row;
  }

  private String formatPlayerInfo(String playerId, RulesTableState table) {
    return playerId
        + this.uiText.getString("table.infoSeparator")
        + this.uiText.getString("table.betPrefix")
        + table.bet(playerId)
        + this.uiText.getString("table.infoSeparator")
        + this.uiText.getString("table.chipsPrefix")
        + table.balance(playerId);
  }

  private void updateResultLabel(Label label, RoundResult result) {
    if (result == null) {
      label.setVisible(false);
      label.setManaged(false);
      return;
    }
    String outcomeText = uiText.containsKey(result.outcomeKey())
        ? uiText.getString(result.outcomeKey())
        : result.outcomeKey();
    String sign = result.netChips() >= 0 ? "+" : "";
    label.setText(outcomeText + "  " + sign + result.netChips());
    label.getStyleClass().removeAll("result-win", "result-lose", "result-push");
    label.getStyleClass().add(resultStyleClass(result));
    label.setVisible(true);
    label.setManaged(true);
  }

  private static String resultStyleClass(RoundResult result) {
    return switch (result.outcomeKey()) {
      case RoundResult.BLACKJACK, RoundResult.WIN -> "result-win";
      case RoundResult.PUSH -> "result-push";
      default -> "result-lose";
    };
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
