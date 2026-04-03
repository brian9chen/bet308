package oogasalad.view.board;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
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

  private final double cardFitWidth;
  private final HandView communityCardsView;
  private final Label potLabel;
  private final Map<String, HandView> playerHandViews;
  private final Map<String, Label> playerInfoLabels;
  private final Map<String, Label> playerResultLabels;
  private final ResourceBundle uiText;

  public PokerTableView(RulesTableState table, double cardFitWidth, ResourceBundle uiText) {
    super(ROOT_SPACING);
    Objects.requireNonNull(table, "table");
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.cardFitWidth = cardFitWidth;
    this.playerHandViews = new LinkedHashMap<>();
    this.playerInfoLabels = new LinkedHashMap<>();
    this.playerResultLabels = new LinkedHashMap<>();

    setPadding(new Insets(ROOT_PADDING));
    setAlignment(Pos.TOP_CENTER);
    getStyleClass().addAll(STYLE_CLASS_POKER_TABLE, STYLE_CLASS_TABLE_ALIAS);

    VBox communityColumn = new VBox(COMMUNITY_SPACING);
    communityColumn.setAlignment(Pos.TOP_CENTER);
    Label communityTitle = new Label(resolveString("table.community", "Community Cards"));
    communityTitle.getStyleClass().add(STYLE_CLASS_COMMUNITY_LABEL);
    communityCardsView = new HandView(cardFitWidth);
    potLabel = new Label(resolveString("table.pot", "Pot") + ": 0");
    potLabel.getStyleClass().add(STYLE_CLASS_POT_LABEL);
    communityColumn.getChildren().addAll(communityTitle, communityCardsView, potLabel);

    Region spacer = new Region();
    VBox.setVgrow(spacer, Priority.ALWAYS);

    VBox playerArea = new VBox(PLAYER_AREA_SPACING);
    playerArea.setAlignment(Pos.BOTTOM_CENTER);
    playerArea.getStyleClass().add(STYLE_CLASS_PLAYER_AREA);
    for (String playerId : table.seatOrder()) {
      playerArea.getChildren().add(buildPlayerRow(playerId, table));
    }

    getChildren().addAll(communityColumn, spacer, playerArea);
  }

  public PokerTableView(RulesTableState table, double cardFitWidth) {
    this(table, cardFitWidth, ResourceBundle.getBundle(DEFAULT_UI_BUNDLE));
  }

  public PokerTableView(RulesTableState table) {
    this(table, DEFAULT_CARD_FIT_WIDTH);
  }

  @Override
  public void refresh(RulesTableState table) {
    Objects.requireNonNull(table, "table");

    // Community cards are stored in the dealer hand slot for poker
    communityCardsView.setCards(table.dealerHand().asUnmodifiableList());

    int totalPot = 0;
    Map<String, RoundResult> results = table.roundResults();
    for (String playerId : table.seatOrder()) {
      totalPot += table.bet(playerId);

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
        updateResultLabel(resultLabel, results.get(playerId));
      }
    }
    potLabel.setText(resolveString("table.pot", "Pot") + ": " + totalPot);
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
    HBox row = new HBox(PLAYER_ROW_SPACING, info, hand, resultLabel);
    row.setAlignment(Pos.CENTER_LEFT);
    row.getStyleClass().add(STYLE_CLASS_PLAYER_ROW);
    return row;
  }

  private String formatPlayerInfo(String playerId, RulesTableState table) {
    return playerId
        + " | " + resolveString("table.betPrefix", "Bet: ") + table.bet(playerId)
        + " | " + resolveString("table.chipsPrefix", "Chips: ") + table.balance(playerId);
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

  private String resolveString(String key, String fallback) {
    return uiText.containsKey(key) ? uiText.getString(key) : fallback;
  }

  public HandView getCommunityCardsView() {
    return communityCardsView;
  }

  public HandView getPlayerHandView(String playerId) {
    return playerHandViews.get(playerId);
  }
}
