package oogasalad.view.board;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.RoundResult;
import oogasalad.model.table.RulesTableState;

/**
 * Poker table view with community cards in the center and player seats arranged around the table.
 * The human player is always at the bottom, opponents arranged in an arc above. Supports up to
 * 8 seats. Shows dealer button, face-down opponent cards, and active player highlights.
 *
 * @author Brian Chen
 */
public class PokerTableView extends VBox implements CardGameTableView {

  private static final double ROOT_SPACING = 10;
  private static final double ROOT_PADDING = 14;
  private static final double COMMUNITY_SPACING = 6;
  private static final double OPPONENT_AREA_SPACING = 8;
  private static final double OPPONENT_ROW_HGAP = 16;
  private static final double PLAYER_ROW_SPACING = 12;
  private static final double DEFAULT_CARD_FIT_WIDTH = 64;
  private static final double OPPONENT_CARD_FIT_WIDTH = 48;
  private static final String DEFAULT_UI_BUNDLE = "i18n.English";

  private static final String STYLE_POKER_TABLE = "poker-table-view";
  private static final String STYLE_TABLE_ALIAS = "table-view";
  private static final String STYLE_COMMUNITY_LABEL = "community-title";
  private static final String STYLE_POT_LABEL = "pot-label";
  private static final String STYLE_PLAYER_AREA = "player-area";
  private static final String STYLE_PLAYER_INFO = "player-table-info";
  private static final String STYLE_PLAYER_ROW = "player-table-row";
  private static final String STYLE_RESULT_LABEL = "round-result-label";
  private static final String STYLE_DEALER_BUTTON = "dealer-button";
  private static final String STYLE_ACTIVE_ROW = "active-player-row";
  private static final String STYLE_OPPONENT_SEAT = "opponent-seat";

  private static final int DEALER_BUTTON_SIZE = 24;

  private final double cardFitWidth;
  private final String humanPlayerId;
  private HandView communityCardsView;
  private Label potLabel;
  private Label turnIndicatorLabel;
  private final Map<String, HandView> playerHandViews = new LinkedHashMap<>();
  private final Map<String, Label> playerInfoLabels = new LinkedHashMap<>();
  private final Map<String, Label> playerResultLabels = new LinkedHashMap<>();
  private final Map<String, Label> dealerButtons = new LinkedHashMap<>();
  private final Map<String, Label> playerBetLabels = new LinkedHashMap<>();
  private final Map<String, Pane> playerRowContainers = new LinkedHashMap<>();
  private final ResourceBundle uiText;

  /**
   * @param table         initial table snapshot
   * @param cardFitWidth  width for the human player's card rendering
   * @param uiText        localized text bundle
   * @param humanPlayerId seat id of the human player (cards shown face-up)
   */
  public PokerTableView(
      RulesTableState table, double cardFitWidth, ResourceBundle uiText,
      String humanPlayerId) {
    super(ROOT_SPACING);
    Objects.requireNonNull(table, "table");
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.cardFitWidth = cardFitWidth;
    this.humanPlayerId = Objects.requireNonNull(humanPlayerId, "humanPlayerId");

    setPadding(new Insets(ROOT_PADDING));
    setAlignment(Pos.TOP_CENTER);
    getStyleClass().addAll(STYLE_POKER_TABLE, STYLE_TABLE_ALIAS);

    List<String> opponents = table.seatOrder().stream()
        .filter(id -> !id.equals(humanPlayerId))
        .toList();

    FlowPane opponentArea = buildOpponentArea(opponents, table);
    VBox communityColumn = buildCommunityColumn();
    Region spacer = new Region();
    VBox.setVgrow(spacer, Priority.ALWAYS);
    HBox humanRow = buildHumanRow(humanPlayerId, table);

    getChildren().addAll(opponentArea, communityColumn, spacer, humanRow);
  }

  public PokerTableView(RulesTableState table, double cardFitWidth, ResourceBundle uiText) {
    this(table, cardFitWidth, uiText,
        table.seatOrder().isEmpty() ? "" : table.seatOrder().get(0));
  }

  public PokerTableView(RulesTableState table, double cardFitWidth) {
    this(table, cardFitWidth, ResourceBundle.getBundle(DEFAULT_UI_BUNDLE));
  }

  public PokerTableView(RulesTableState table) {
    this(table, DEFAULT_CARD_FIT_WIDTH);
  }

  @Override
  public void refresh(GameTable table) {
    Objects.requireNonNull(table, "table");
    if (!(table instanceof RulesTableState rts)) {
      throw new IllegalStateException("PokerTableView requires RulesTableState");
    }
    communityCardsView.setCards(rts.dealerHand().asUnmodifiableList());

    int currentBets = 0;
    Map<String, RoundResult> results = rts.roundResults();
    boolean showdown = rts.phase() == GamePhase.SHOWDOWN
        || rts.phase() == GamePhase.ROUND_COMPLETE
        || rts.phase() == GamePhase.RESOLUTION;

    for (String playerId : rts.seatOrder()) {
      currentBets += rts.bet(playerId);
      refreshPlayerHand(playerId, rts, showdown);
      refreshPlayerInfo(playerId, rts);
      refreshResultLabel(playerId, results.get(playerId));
      refreshDealerButton(playerId, rts);
      refreshActiveHighlight(playerId, rts);
      refreshBetLabel(playerId, rts);
    }
    int totalPot = rts.pot() + currentBets;
    potLabel.setText(uiText.getString("table.pot") + ": " + totalPot);
    refreshTurnIndicator(rts);
  }

  private void refreshTurnIndicator(RulesTableState table) {
    if (isPlayerActionPhase(table.phase())) {
      String active = table.activePlayerId();
      boolean isYou = active.equals(humanPlayerId);
      turnIndicatorLabel.setText(isYou ? "Your turn" : active + "'s turn...");
      turnIndicatorLabel.setVisible(true);
      turnIndicatorLabel.setManaged(true);
    } else if (table.phase() == GamePhase.ROUND_COMPLETE) {
      turnIndicatorLabel.setText("Round over — click New Round");
      turnIndicatorLabel.setVisible(true);
      turnIndicatorLabel.setManaged(true);
    } else {
      turnIndicatorLabel.setVisible(false);
      turnIndicatorLabel.setManaged(false);
    }
  }

  public HandView getCommunityCardsView() {
    return communityCardsView;
  }

  public HandView getPlayerHandView(String playerId) {
    return playerHandViews.get(playerId);
  }

  // =========================================================================
  // Layout builders
  // =========================================================================

  private VBox buildCommunityColumn() {
    VBox col = new VBox(COMMUNITY_SPACING);
    col.setAlignment(Pos.TOP_CENTER);
    Label title = new Label(uiText.getString("table.community"));
    title.getStyleClass().add(STYLE_COMMUNITY_LABEL);
    communityCardsView = new HandView(cardFitWidth);
    potLabel = new Label(uiText.getString("table.pot") + ": 0");
    potLabel.getStyleClass().add(STYLE_POT_LABEL);
    turnIndicatorLabel = new Label();
    turnIndicatorLabel.getStyleClass().add("turn-indicator");
    col.getChildren().addAll(turnIndicatorLabel, title, communityCardsView, potLabel);
    return col;
  }

  private FlowPane buildOpponentArea(List<String> opponents, RulesTableState table) {
    FlowPane area = new FlowPane(OPPONENT_ROW_HGAP, OPPONENT_AREA_SPACING);
    area.setAlignment(Pos.TOP_CENTER);
    area.getStyleClass().add(STYLE_PLAYER_AREA);
    for (String opponentId : opponents) {
      area.getChildren().add(buildOpponentSeat(opponentId, table));
    }
    return area;
  }

  private VBox buildOpponentSeat(String playerId, RulesTableState table) {
    Label info = createInfoLabel(playerId, table);
    HandView hand = new HandView(OPPONENT_CARD_FIT_WIDTH);
    playerHandViews.put(playerId, hand);

    Label dealerBtn = createDealerButton(playerId);
    Label resultLabel = createResultLabel(playerId);
    Label betLabel = createBetLabel(playerId, table);

    HBox topRow = new HBox(6, dealerBtn, info);
    topRow.setAlignment(Pos.CENTER);

    VBox seat = new VBox(4, topRow, hand, betLabel, resultLabel);
    seat.setAlignment(Pos.TOP_CENTER);
    seat.setPadding(new Insets(6));
    seat.getStyleClass().addAll(STYLE_PLAYER_ROW, STYLE_OPPONENT_SEAT);
    playerRowContainers.put(playerId, seat);
    return seat;
  }

  private HBox buildHumanRow(String playerId, RulesTableState table) {
    Label info = createInfoLabel(playerId, table);
    HandView hand = new HandView(cardFitWidth);
    playerHandViews.put(playerId, hand);

    Label dealerBtn = createDealerButton(playerId);
    Label resultLabel = createResultLabel(playerId);
    Label betLabel = createBetLabel(playerId, table);

    HBox row = new HBox(PLAYER_ROW_SPACING, dealerBtn, info, hand, betLabel, resultLabel);
    row.setAlignment(Pos.CENTER);
    row.setPadding(new Insets(8, 12, 8, 12));
    row.getStyleClass().add(STYLE_PLAYER_ROW);
    playerRowContainers.put(playerId, row);
    return row;
  }

  // =========================================================================
  // Shared widget creators
  // =========================================================================

  private Label createInfoLabel(String playerId, RulesTableState table) {
    Label info = new Label(formatPlayerInfo(playerId, table));
    info.getStyleClass().add(STYLE_PLAYER_INFO);
    playerInfoLabels.put(playerId, info);
    return info;
  }

  private Label createResultLabel(String playerId) {
    Label lbl = new Label();
    lbl.getStyleClass().add(STYLE_RESULT_LABEL);
    lbl.setVisible(false);
    lbl.setManaged(false);
    playerResultLabels.put(playerId, lbl);
    return lbl;
  }

  private Label createDealerButton(String playerId) {
    Label btn = new Label("D");
    btn.getStyleClass().add(STYLE_DEALER_BUTTON);
    btn.setMinSize(DEALER_BUTTON_SIZE, DEALER_BUTTON_SIZE);
    btn.setMaxSize(DEALER_BUTTON_SIZE, DEALER_BUTTON_SIZE);
    btn.setAlignment(Pos.CENTER);
    btn.setVisible(false);
    btn.setManaged(false);
    dealerButtons.put(playerId, btn);
    return btn;
  }

  private Label createBetLabel(String playerId, RulesTableState table) {
    Label label = new Label(formatBet(table.bet(playerId)));
    label.getStyleClass().add(STYLE_POT_LABEL);
    playerBetLabels.put(playerId, label);
    return label;
  }

  // =========================================================================
  // Refresh helpers
  // =========================================================================

  private void refreshPlayerHand(String playerId, RulesTableState table, boolean showdown) {
    HandView hv = playerHandViews.get(playerId);
    if (hv == null) {
      return;
    }
    if (table.isPlayerInactive(playerId)) {
      hv.getChildren().clear();
      return;
    }
    hv.setCards(table.playerHand(playerId).asUnmodifiableList());
    boolean isHuman = playerId.equals(humanPlayerId);
    boolean reveal = isHuman || showdown;
    if (!reveal) {
      for (int i = 0; i < hv.getChildren().size(); i++) {
        hv.setCardFaceUp(i, false);
      }
    }
  }

  private void refreshPlayerInfo(String playerId, RulesTableState table) {
    Label info = playerInfoLabels.get(playerId);
    if (info != null) {
      info.setText(formatPlayerInfo(playerId, table));
    }
  }

  private void refreshResultLabel(String playerId, RoundResult result) {
    Label lbl = playerResultLabels.get(playerId);
    if (lbl == null) {
      return;
    }
    if (result == null) {
      lbl.setVisible(false);
      lbl.setManaged(false);
      return;
    }
    String outcomeText = uiText.containsKey(result.outcomeKey())
        ? uiText.getString(result.outcomeKey()) : result.outcomeKey();
    String sign = result.netChips() >= 0 ? "+" : "";
    lbl.setText(outcomeText + "  " + sign + result.netChips());
    lbl.getStyleClass().removeAll("result-win", "result-lose", "result-push");
    lbl.getStyleClass().add(resultStyleClass(result));
    lbl.setVisible(true);
    lbl.setManaged(true);
  }

  private void refreshDealerButton(String playerId, RulesTableState table) {
    Label btn = dealerButtons.get(playerId);
    if (btn == null) {
      return;
    }
    int seatIdx = table.seatOrder().indexOf(playerId);
    boolean isDealer = seatIdx == table.dealerButtonIndex();
    btn.setVisible(isDealer);
    btn.setManaged(isDealer);
  }

  private void refreshActiveHighlight(String playerId, RulesTableState table) {
    Pane row = playerRowContainers.get(playerId);
    if (row == null) {
      return;
    }
    boolean isActive = playerId.equals(table.activePlayerId())
        && isPlayerActionPhase(table.phase());
    if (isActive) {
      if (!row.getStyleClass().contains(STYLE_ACTIVE_ROW)) {
        row.getStyleClass().add(STYLE_ACTIVE_ROW);
      }
    } else {
      row.getStyleClass().remove(STYLE_ACTIVE_ROW);
    }
  }

  private void refreshBetLabel(String playerId, RulesTableState table) {
    Label label = playerBetLabels.get(playerId);
    if (label == null) {
      return;
    }
    label.setText(formatBet(table.bet(playerId)));
  }

  private String formatBet(int bet) {
    return bet > 0 ? uiText.getString("table.betPrefix") + bet : "";
  }

  // =========================================================================
  // Formatting and style
  // =========================================================================

  private String formatPlayerInfo(String playerId, RulesTableState table) {
    String status = table.isPlayerInactive(playerId) ? " [Fold]" : "";
    return playerId + status
        + " | " + uiText.getString("table.chipsPrefix") + table.balance(playerId);
  }

  private static String resultStyleClass(RoundResult result) {
    return switch (result.outcomeKey()) {
      case RoundResult.POT_WIN, RoundResult.WIN -> "result-win";
      case RoundResult.PUSH -> "result-push";
      default -> "result-lose";
    };
  }

  private static boolean isPlayerActionPhase(GamePhase phase) {
    return phase == GamePhase.PRE_FLOP || phase == GamePhase.FLOP
        || phase == GamePhase.TURN || phase == GamePhase.RIVER;
  }

}
