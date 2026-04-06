package oogasalad.view.board;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import oogasalad.model.rules.GamePhase;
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
  private static final String STYLE_CHIP_COLUMN = "player-chip-column";
  private static final String STYLE_CHIP_LANE = "table-chip-lane";
  private static final String STYLE_CHIP_TOKEN = "table-chip-token";
  private static final String STYLE_DEALER_BUTTON = "dealer-button";
  private static final String STYLE_ACTIVE_ROW = "active-player-row";
  private static final String STYLE_OPPONENT_SEAT = "opponent-seat";

  private static final int MAX_VISIBLE_TOKENS_PER_LANE = 16;
  private static final int HIGH_DENOMINATION_THRESHOLD = 100;
  private static final int MEDIUM_DENOMINATION_THRESHOLD = 50;
  private static final int LOW_DENOMINATION_THRESHOLD = 10;
  private static final String CHIP_COLOR_HIGH = "#8e24aa";
  private static final String CHIP_COLOR_MEDIUM = "#fb8c00";
  private static final String CHIP_COLOR_LOW = "#26a69a";
  private static final String CHIP_COLOR_BASE = "#5c6bc0";
  private static final int CHIP_TOKEN_SIZE_PX = 14;
  private static final int CHIP_TOKEN_BORDER_RADIUS = 999;
  private static final String CHIP_TOKEN_BORDER_COLOR = "rgba(255,255,255,0.55)";

  private static final int DEALER_BUTTON_SIZE = 24;
  private static final Duration WIN_CHIP_ANIMATION_DURATION = Duration.millis(180);

  private final double cardFitWidth;
  private final String humanPlayerId;
  private HandView communityCardsView;
  private Label potLabel;
  private final Map<String, HandView> playerHandViews = new LinkedHashMap<>();
  private final Map<String, Label> playerInfoLabels = new LinkedHashMap<>();
  private final Map<String, Label> playerResultLabels = new LinkedHashMap<>();
  private final Map<String, Label> dealerButtons = new LinkedHashMap<>();
  private final Map<String, FlowPane> playerBetChipLanes = new LinkedHashMap<>();
  private final Map<String, Pane> playerRowContainers = new LinkedHashMap<>();
  private final Map<String, Integer> lastBetByPlayer = new LinkedHashMap<>();
  private final List<Integer> chipDenominations;
  private final ResourceBundle uiText;

  /**
   * @param table             initial table snapshot
   * @param cardFitWidth      width for the human player's card rendering
   * @param uiText            localized text bundle
   * @param chipDenominations chip values used for felt visualization
   * @param humanPlayerId     seat id of the human player (cards shown face-up)
   */
  public PokerTableView(
      RulesTableState table, double cardFitWidth, ResourceBundle uiText,
      List<Integer> chipDenominations, String humanPlayerId) {
    super(ROOT_SPACING);
    Objects.requireNonNull(table, "table");
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.cardFitWidth = cardFitWidth;
    this.humanPlayerId = Objects.requireNonNull(humanPlayerId, "humanPlayerId");
    this.chipDenominations = normalizeChipDenominations(chipDenominations);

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

  public PokerTableView(
      RulesTableState table, double cardFitWidth, ResourceBundle uiText,
      List<Integer> chipDenominations) {
    this(table, cardFitWidth, uiText, chipDenominations,
        table.seatOrder().isEmpty() ? "" : table.seatOrder().get(0));
  }

  public PokerTableView(RulesTableState table, double cardFitWidth, ResourceBundle uiText) {
    this(table, cardFitWidth, uiText, List.of());
  }

  public PokerTableView(RulesTableState table, double cardFitWidth) {
    this(table, cardFitWidth, ResourceBundle.getBundle(DEFAULT_UI_BUNDLE), List.of());
  }

  public PokerTableView(RulesTableState table) {
    this(table, DEFAULT_CARD_FIT_WIDTH);
  }

  @Override
  public void refresh(RulesTableState table) {
    Objects.requireNonNull(table, "table");
    communityCardsView.setCards(table.dealerHand().asUnmodifiableList());

    int totalPot = 0;
    Map<String, RoundResult> results = table.roundResults();
    boolean showdown = table.phase() == GamePhase.SHOWDOWN
        || table.phase() == GamePhase.ROUND_COMPLETE
        || table.phase() == GamePhase.RESOLUTION;

    for (String playerId : table.seatOrder()) {
      totalPot += table.bet(playerId);
      refreshPlayerHand(playerId, table, showdown);
      refreshPlayerInfo(playerId, table);
      refreshResultLabel(playerId, results.get(playerId));
      refreshDealerButton(playerId, table);
      refreshActiveHighlight(playerId, table);
      refreshChipLanes(playerId, table, results.get(playerId));
    }
    potLabel.setText(uiText.getString("table.pot") + ": " + totalPot);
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
    col.getChildren().addAll(title, communityCardsView, potLabel);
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

    FlowPane chipLane = createChipLane(playerId);
    HBox topRow = new HBox(6, dealerBtn, info);
    topRow.setAlignment(Pos.CENTER);

    VBox seat = new VBox(4, topRow, hand, chipLane, resultLabel);
    seat.setAlignment(Pos.TOP_CENTER);
    seat.setPadding(new Insets(6));
    seat.getStyleClass().addAll(STYLE_PLAYER_ROW, STYLE_OPPONENT_SEAT);
    playerRowContainers.put(playerId, seat);
    lastBetByPlayer.put(playerId, table.bet(playerId));
    return seat;
  }

  private HBox buildHumanRow(String playerId, RulesTableState table) {
    Label info = createInfoLabel(playerId, table);
    HandView hand = new HandView(cardFitWidth);
    playerHandViews.put(playerId, hand);

    Label dealerBtn = createDealerButton(playerId);
    Label resultLabel = createResultLabel(playerId);
    FlowPane chipLane = createChipLane(playerId);

    VBox chipColumn = new VBox(4, chipLane);
    chipColumn.getStyleClass().add(STYLE_CHIP_COLUMN);

    HBox row = new HBox(PLAYER_ROW_SPACING, dealerBtn, info, hand, chipColumn, resultLabel);
    row.setAlignment(Pos.CENTER);
    row.setPadding(new Insets(8, 12, 8, 12));
    row.getStyleClass().add(STYLE_PLAYER_ROW);
    playerRowContainers.put(playerId, row);
    lastBetByPlayer.put(playerId, table.bet(playerId));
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

  private FlowPane createChipLane(String playerId) {
    FlowPane lane = new FlowPane(4, 3);
    lane.getStyleClass().add(STYLE_CHIP_LANE);
    playerBetChipLanes.put(playerId, lane);
    return lane;
  }

  // =========================================================================
  // Refresh helpers
  // =========================================================================

  private void refreshPlayerHand(String playerId, RulesTableState table, boolean showdown) {
    HandView hv = playerHandViews.get(playerId);
    if (hv == null) {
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
    boolean isDealer = seatIdx == 0; // seat 0 is always button in single-player for now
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

  private void refreshChipLanes(String playerId, RulesTableState table, RoundResult roundResult) {
    FlowPane lane = playerBetChipLanes.get(playerId);
    if (lane == null) {
      return;
    }
    int currentBet = table.bet(playerId);
    int previousBet = lastBetByPlayer.getOrDefault(playerId, currentBet);
    int winAmount = (roundResult != null && roundResult.netChips() > 0)
        ? roundResult.netChips() : 0;
    int baseFeltAmount = currentBet;
    if (currentBet == 0 && winAmount > 0) {
      baseFeltAmount = previousBet;
    }
    renderChipLane(lane, baseFeltAmount, winAmount);
    lastBetByPlayer.put(playerId, currentBet);
  }

  // =========================================================================
  // Formatting and style
  // =========================================================================

  private String formatPlayerInfo(String playerId, RulesTableState table) {
    String status = table.isPlayerInactive(playerId) ? " [Fold]" : "";
    return playerId + status
        + " | " + uiText.getString("table.betPrefix") + table.bet(playerId)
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

  // =========================================================================
  // Chip rendering
  // =========================================================================

  private void renderChipLane(FlowPane lane, int baseAmount, int winAmount) {
    int total = Math.max(0, baseAmount) + Math.max(0, winAmount);
    Map<Integer, Integer> totalCounts = decomposeAmount(total);
    Map<Integer, Integer> winCounts = decomposeAmount(Math.max(0, winAmount));
    lane.getChildren().clear();

    int rendered = 0;
    for (int denom : chipDenominations) {
      int totalCount = totalCounts.getOrDefault(denom, 0);
      int winCount = winCounts.getOrDefault(denom, 0);
      int baseCount = Math.max(0, totalCount - winCount);
      for (int i = 0; i < totalCount && rendered < MAX_VISIBLE_TOKENS_PER_LANE; i++) {
        Label chip = buildChipToken(denom);
        lane.getChildren().add(chip);
        if (i >= baseCount && winAmount > 0) {
          animateWinChip(chip);
        }
        rendered++;
      }
      if (rendered >= MAX_VISIBLE_TOKENS_PER_LANE) {
        break;
      }
    }
  }

  private Label buildChipToken(int denomination) {
    Label chip = new Label();
    chip.getStyleClass().add(STYLE_CHIP_TOKEN);
    chip.setStyle(chipColorStyle(denomination));
    return chip;
  }

  private void animateWinChip(Label chip) {
    chip.setTranslateY(-10);
    TranslateTransition drop = new TranslateTransition(WIN_CHIP_ANIMATION_DURATION, chip);
    drop.setFromY(-10);
    drop.setToY(0);
    ScaleTransition pop = new ScaleTransition(WIN_CHIP_ANIMATION_DURATION, chip);
    pop.setFromX(0.65);
    pop.setFromY(0.65);
    pop.setToX(1.0);
    pop.setToY(1.0);
    new javafx.animation.ParallelTransition(drop, pop).play();
  }

  private Map<Integer, Integer> decomposeAmount(int amount) {
    Map<Integer, Integer> counts = new LinkedHashMap<>();
    int remaining = Math.max(0, amount);
    for (int denom : chipDenominations) {
      counts.put(denom, remaining / denom);
      remaining %= denom;
    }
    return counts;
  }

  private String chipColorStyle(int value) {
    String color = resolveChipColor(value);
    return "-fx-background-color: " + color + ";"
        + "-fx-min-width: " + CHIP_TOKEN_SIZE_PX + ";"
        + "-fx-min-height: " + CHIP_TOKEN_SIZE_PX + ";"
        + "-fx-max-width: " + CHIP_TOKEN_SIZE_PX + ";"
        + "-fx-max-height: " + CHIP_TOKEN_SIZE_PX + ";"
        + "-fx-background-radius: " + CHIP_TOKEN_BORDER_RADIUS + ";"
        + "-fx-border-radius: " + CHIP_TOKEN_BORDER_RADIUS + ";"
        + "-fx-border-color: " + CHIP_TOKEN_BORDER_COLOR + ";";
  }

  private String resolveChipColor(int value) {
    if (value >= HIGH_DENOMINATION_THRESHOLD) return CHIP_COLOR_HIGH;
    if (value >= MEDIUM_DENOMINATION_THRESHOLD) return CHIP_COLOR_MEDIUM;
    if (value >= LOW_DENOMINATION_THRESHOLD) return CHIP_COLOR_LOW;
    return CHIP_COLOR_BASE;
  }

  private List<Integer> normalizeChipDenominations(List<Integer> configured) {
    if (configured == null || configured.isEmpty()) {
      return List.of();
    }
    return configured.stream()
        .filter(v -> v != null && v > 0)
        .distinct()
        .sorted(Collections.reverseOrder())
        .toList();
  }
}
