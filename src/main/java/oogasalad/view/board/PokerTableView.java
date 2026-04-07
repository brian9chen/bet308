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
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.RoundResult;
import oogasalad.model.table.RulesTableState;

/**
 * Poker table layout: community cards in the center, pot display, and one row per seated player
 * showing hole cards (face-down for opponents), bet, and chip count. Reuses {@link HandView} for
 * card rendering.
 *
 * <p>This is a skeleton — the layout is functional but game logic integration (showdown reveal,
 * side pots, etc.) will be filled in once {@code PokerRules} is implemented.
 *
 * @author Brian Chen
 */
public class PokerTableView extends VBox implements CardGameTableView {

  private static final double ROOT_SPACING = 14;
  private static final double ROOT_PADDING = 20;
  private static final double COMMUNITY_SPACING = 8;
  private static final double PLAYER_AREA_SPACING = 10;
  private static final double PLAYER_ROW_SPACING = 14;
  private static final double DEFAULT_CARD_FIT_WIDTH = 72;
  private static final String DEFAULT_UI_BUNDLE = "i18n.English";

  private static final String STYLE_CLASS_POKER_TABLE = "poker-table-view";
  private static final String STYLE_CLASS_TABLE_ALIAS = "table-view";
  private static final String STYLE_CLASS_COMMUNITY_LABEL = "community-title";
  private static final String STYLE_CLASS_POT_LABEL = "pot-label";
  private static final String STYLE_CLASS_PLAYER_AREA = "player-area";
  private static final String STYLE_CLASS_PLAYER_INFO = "player-table-info";
  private static final String STYLE_CLASS_PLAYER_ROW = "player-table-row";
  private static final String STYLE_CLASS_RESULT_LABEL = "round-result-label";
  private static final String STYLE_CLASS_CHIP_COLUMN = "player-chip-column";
  private static final String STYLE_CLASS_CHIP_LANE = "table-chip-lane";
  private static final String STYLE_CLASS_CHIP_TOKEN = "table-chip-token";
  private static final int MAX_VISIBLE_TOKENS_PER_LANE = 24;
  private static final int HIGH_DENOMINATION_THRESHOLD = 100;
  private static final int MEDIUM_DENOMINATION_THRESHOLD = 50;
  private static final int LOW_DENOMINATION_THRESHOLD = 10;
  private static final String CHIP_COLOR_HIGH = "#8e24aa";
  private static final String CHIP_COLOR_MEDIUM = "#fb8c00";
  private static final String CHIP_COLOR_LOW = "#26a69a";
  private static final String CHIP_COLOR_BASE = "#5c6bc0";
  private static final int CHIP_TOKEN_SIZE_PX = 16;
  private static final int CHIP_TOKEN_BORDER_RADIUS_PX = 999;
  private static final String CHIP_TOKEN_BORDER_COLOR = "rgba(255,255,255,0.55)";

  private final double cardFitWidth;
  private final HandView communityCardsView;
  private final Label potLabel;
  private final Map<String, HandView> playerHandViews;
  private final Map<String, Label> playerInfoLabels;
  private final Map<String, Label> playerResultLabels;
  private final Map<String, FlowPane> playerBetChipLanes;
  private final Map<String, Integer> lastBetByPlayer;
  private final List<Integer> chipDenominations;
  private final ResourceBundle uiText;

  /**
   * Creates a poker table view with explicit localization and chip denomination visuals.
   *
   * @param table initial table snapshot
   * @param cardFitWidth width for card rendering
   * @param uiText localized text bundle
   * @param chipDenominations chip values used for felt visualization
   */
  public PokerTableView(
      RulesTableState table, double cardFitWidth, ResourceBundle uiText, List<Integer> chipDenominations) {
    super(ROOT_SPACING);
    Objects.requireNonNull(table, "table");
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.cardFitWidth = cardFitWidth;
    this.chipDenominations = normalizeChipDenominations(chipDenominations);
    this.playerHandViews = new LinkedHashMap<>();
    this.playerInfoLabels = new LinkedHashMap<>();
    this.playerResultLabels = new LinkedHashMap<>();
    this.playerBetChipLanes = new LinkedHashMap<>();
    this.lastBetByPlayer = new LinkedHashMap<>();

    setPadding(new Insets(ROOT_PADDING));
    setAlignment(Pos.TOP_CENTER);
    getStyleClass().addAll(STYLE_CLASS_POKER_TABLE, STYLE_CLASS_TABLE_ALIAS);

    VBox communityColumn = new VBox(COMMUNITY_SPACING);
    communityColumn.setAlignment(Pos.TOP_CENTER);
    Label communityTitle = new Label(uiText.getString("table.community"));
    communityTitle.getStyleClass().add(STYLE_CLASS_COMMUNITY_LABEL);
    communityCardsView = new HandView(cardFitWidth);
    potLabel = new Label(uiText.getString("table.pot") + ": 0");
    potLabel.getStyleClass().add(STYLE_CLASS_POT_LABEL);
    communityColumn.getChildren().addAll(communityTitle, communityCardsView, potLabel);

    Region spacer = new Region();
    VBox.setVgrow(spacer, Priority.ALWAYS);

    VBox playerArea = new VBox(PLAYER_AREA_SPACING);
    playerArea.setAlignment(Pos.BOTTOM_CENTER);
    playerArea.getStyleClass().add(STYLE_CLASS_PLAYER_AREA);
    for (String playerId : table.seatOrder()) {
      playerArea.getChildren().add(buildPlayerRow(playerId, table));
      lastBetByPlayer.put(playerId, table.bet(playerId));
    }

    getChildren().addAll(communityColumn, spacer, playerArea);
  }

  /**
   * Creates a poker table view using a localized text bundle and default chip visual set.
   *
   * @param table initial table snapshot
   * @param cardFitWidth width for card rendering
   * @param uiText localized text bundle
   */
  public PokerTableView(RulesTableState table, double cardFitWidth, ResourceBundle uiText) {
    this(table, cardFitWidth, uiText, List.of());
  }

  /**
   * Creates a poker table view using default localization and chip visual set.
   *
   * @param table initial table snapshot
   * @param cardFitWidth width for card rendering
   */
  public PokerTableView(RulesTableState table, double cardFitWidth) {
    this(table, cardFitWidth, ResourceBundle.getBundle(DEFAULT_UI_BUNDLE), List.of());
  }

  /**
   * Creates a poker table view with default card width and localization.
   *
   * @param table initial table snapshot
   */
  public PokerTableView(RulesTableState table) {
    this(table, DEFAULT_CARD_FIT_WIDTH);
  }

  @Override
  public void refresh(GameTable table) {
    RulesTableState rts = requireRulesTable(table);
    Objects.requireNonNull(rts, "table");

    // Community cards are stored in the dealer hand slot for poker
    communityCardsView.setCards(rts.dealerHand().asUnmodifiableList());

    int totalPot = 0;
    Map<String, RoundResult> results = rts.roundResults();
    for (String playerId : rts.seatOrder()) {
      totalPot += rts.bet(playerId);

      HandView hv = playerHandViews.get(playerId);
      if (hv != null) {
        hv.setCards(rts.playerHand(playerId).asUnmodifiableList());
      }
      Label info = playerInfoLabels.get(playerId);
      if (info != null) {
        info.setText(formatPlayerInfo(playerId, rts));
      }
      Label resultLabel = playerResultLabels.get(playerId);
      if (resultLabel != null) {
        updateResultLabel(resultLabel, results.get(playerId));
      }
      refreshChipLanes(playerId, rts, results.get(playerId));
    }
    potLabel.setText(uiText.getString("table.pot") + ": " + totalPot);
  }

  private static RulesTableState requireRulesTable(GameTable table) {
    if (table instanceof RulesTableState rts) {
      return rts;
    }
    throw new IllegalStateException("PokerTableView requires RulesTableState");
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

    VBox chipColumn = new VBox(4);
    chipColumn.getStyleClass().add(STYLE_CLASS_CHIP_COLUMN);
    FlowPane betLane = new FlowPane(6, 4);
    betLane.getStyleClass().add(STYLE_CLASS_CHIP_LANE);
    playerBetChipLanes.put(playerId, betLane);
    chipColumn.getChildren().add(betLane);
    HBox row = new HBox(PLAYER_ROW_SPACING, info, hand, chipColumn, resultLabel);
    row.setAlignment(Pos.CENTER_LEFT);
    row.getStyleClass().add(STYLE_CLASS_PLAYER_ROW);
    refreshChipLanes(playerId, table, null);
    return row;
  }

  private String formatPlayerInfo(String playerId, RulesTableState table) {
    return playerId
        + " | " + uiText.getString("table.betPrefix") + table.bet(playerId)
        + " | " + uiText.getString("table.chipsPrefix") + table.balance(playerId);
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
      case RoundResult.POT_WIN, RoundResult.WIN -> "result-win";
      case RoundResult.PUSH -> "result-push";
      default -> "result-lose";
    };
  }

  private void refreshChipLanes(String playerId, RulesTableState table, RoundResult roundResult) {
    FlowPane betLane = playerBetChipLanes.get(playerId);
    if (betLane == null) {
      return;
    }
    int currentBet = table.bet(playerId);
    int previousBet = lastBetByPlayer.getOrDefault(playerId, currentBet);
    int winAmount = (roundResult != null && roundResult.netChips() > 0) ? roundResult.netChips() : 0;
    int baseFeltAmount = currentBet;
    if (currentBet == 0 && winAmount > 0) {
      baseFeltAmount = previousBet;
    }
    renderChipLaneWithWinAnimation(betLane, baseFeltAmount, winAmount);
    lastBetByPlayer.put(playerId, currentBet);
  }

  private void renderChipLaneWithWinAnimation(FlowPane lane, int baseAmount, int winAmount) {
    int total = Math.max(0, baseAmount) + Math.max(0, winAmount);
    Map<Integer, Integer> totalCounts = decomposeAmount(total);
    Map<Integer, Integer> winCounts = decomposeAmount(Math.max(0, winAmount));
    lane.getChildren().clear();

    int tokensRendered = 0;
    for (int denomination : chipDenominations) {
      int totalCountForDenomination = totalCounts.getOrDefault(denomination, 0);
      int winCountForDenomination = winCounts.getOrDefault(denomination, 0);
      int baseCountForDenomination = Math.max(0, totalCountForDenomination - winCountForDenomination);
      for (int i = 0; i < totalCountForDenomination && tokensRendered < MAX_VISIBLE_TOKENS_PER_LANE; i++) {
        Label chip = buildChipToken(denomination);
        lane.getChildren().add(chip);
        if (i >= baseCountForDenomination && winAmount > 0) {
          animateWinChipJoin(chip);
        }
        tokensRendered++;
      }
      if (tokensRendered >= MAX_VISIBLE_TOKENS_PER_LANE) {
        break;
      }
    }
  }

  private Label buildChipToken(int denomination) {
    Label chip = new Label();
    chip.getStyleClass().add(STYLE_CLASS_CHIP_TOKEN);
    chip.setStyle(chipColorStyle(denomination));
    return chip;
  }

  private void animateWinChipJoin(Label chip) {
    chip.setTranslateY(-10);
    TranslateTransition drop = new TranslateTransition(Duration.millis(180), chip);
    drop.setFromY(-10);
    drop.setToY(0);
    ScaleTransition pop = new ScaleTransition(Duration.millis(180), chip);
    pop.setFromX(0.65);
    pop.setFromY(0.65);
    pop.setToX(1.0);
    pop.setToY(1.0);
    new javafx.animation.ParallelTransition(drop, pop).play();
  }

  private Map<Integer, Integer> decomposeAmount(int amount) {
    Map<Integer, Integer> counts = emptyChipCountMap();
    int remaining = Math.max(0, amount);
    for (int denomination : chipDenominations) {
      int count = remaining / denomination;
      counts.put(denomination, count);
      remaining -= count * denomination;
    }
    return counts;
  }

  private Map<Integer, Integer> emptyChipCountMap() {
    Map<Integer, Integer> counts = new LinkedHashMap<>();
    for (int denomination : chipDenominations) {
      counts.put(denomination, 0);
    }
    return counts;
  }

  private List<Integer> normalizeChipDenominations(List<Integer> configured) {
    if (configured == null || configured.isEmpty()) {
      return List.of();
    }
    return configured.stream()
        .filter(value -> value != null && value > 0)
        .distinct()
        .sorted(Collections.reverseOrder())
        .toList();
  }

  private String chipColorStyle(int value) {
    String color = resolveChipColor(value);
    return "-fx-background-color: " + color + ";"
        + "-fx-min-width: " + CHIP_TOKEN_SIZE_PX + ";"
        + "-fx-min-height: " + CHIP_TOKEN_SIZE_PX + ";"
        + "-fx-max-width: " + CHIP_TOKEN_SIZE_PX + ";"
        + "-fx-max-height: " + CHIP_TOKEN_SIZE_PX + ";"
        + "-fx-background-radius: " + CHIP_TOKEN_BORDER_RADIUS_PX + ";"
        + "-fx-border-radius: " + CHIP_TOKEN_BORDER_RADIUS_PX + ";"
        + "-fx-border-color: " + CHIP_TOKEN_BORDER_COLOR + ";";
  }

  private String resolveChipColor(int value) {
    if (value >= HIGH_DENOMINATION_THRESHOLD) {
      return CHIP_COLOR_HIGH;
    }
    if (value >= MEDIUM_DENOMINATION_THRESHOLD) {
      return CHIP_COLOR_MEDIUM;
    }
    if (value >= LOW_DENOMINATION_THRESHOLD) {
      return CHIP_COLOR_LOW;
    }
    return CHIP_COLOR_BASE;
  }

  /**
   * Exposes the community card renderer for tests and wiring.
   *
   * @return community cards hand view
   */
  public HandView getCommunityCardsView() {
    return communityCardsView;
  }

  /**
   * Exposes a player's hand view by seat id.
   *
   * @param playerId seat id
   * @return player hand renderer, or null if unknown
   */
  public HandView getPlayerHandView(String playerId) {
    return playerHandViews.get(playerId);
  }
}
