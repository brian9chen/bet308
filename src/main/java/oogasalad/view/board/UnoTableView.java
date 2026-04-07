package oogasalad.view.board;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import oogasalad.model.data.Card;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.uno.UnoCardMapper;
import oogasalad.view.card.CardView;

/**
 * UNO layout: current phase, top discard card, draw pile (face-down card back + count), and one
 * row per seat with a hand strip. Discard uses {@link GameTable#dealerHand()} per {@link
 * oogasalad.model.table.UnoRulesTableState}.
 *
 * <p>The {@code interactivePlayerId} hand is wired so a click sends {@link ActionType#PLAY_CARD} via
 * {@code onPlayCard} with the card id; legality is enforced by the engine.
 *
 * @author Ashley Ruan
 */
public class UnoTableView extends VBox implements CardGameTableView {

  private static final double ROOT_SPACING = 14;
  private static final double ROOT_PADDING = 20;
  private static final String STYLE_CLASS = "uno-table-view";
  private static final String STYLE_PLAYABLE = "uno-card-playable";
  private static final String STYLE_DRAW_PILE_CARD = "uno-draw-pile-card";

  /** Placeholder identity so {@link CardView} loads UNO card-back art for the stock. */
  private static final Card DRAW_PILE_PLACEHOLDER =
      new Card(
          "uno_draw_pile__placeholder",
          "wild",
          "wild",
          Map.of(UnoCardMapper.ATTR_UNO_TYPE_ID, "wild_plain"));

  private final double cardFitWidth;
  private final ResourceBundle uiText;
  private final GameRules rules;
  private final String interactivePlayerId;
  private final Consumer<String> onPlayCard;
  private final HandView discardView;
  private final CardView drawPileCardView;
  private final Label drawPileLabel;
  private final Label phaseLabel;
  private final Map<String, HandView> playerHandViews;
  private final Map<String, Label> playerInfoLabels;

  /**
   * @param table               initial snapshot (seat order drives rows)
   * @param cardFitWidth        width for {@link oogasalad.view.card.CardView}
   * @param uiText              localized labels
   * @param rules                 rules used to decide when {@code PLAY_CARD} is legal for the human
   * @param interactivePlayerId seat id that may click cards (e.g. localized "You")
   * @param onPlayCard          invoked with {@link oogasalad.model.data.Card#getId()} when a hand
   *                            card is clicked while {@code PLAY_CARD} is available
   */
  public UnoTableView(
      GameTable table,
      double cardFitWidth,
      ResourceBundle uiText,
      GameRules rules,
      String interactivePlayerId,
      Consumer<String> onPlayCard) {
    super(ROOT_SPACING);
    Objects.requireNonNull(table, "table");
    this.cardFitWidth = cardFitWidth;
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.rules = Objects.requireNonNull(rules, "rules");
    this.interactivePlayerId = Objects.requireNonNull(interactivePlayerId, "interactivePlayerId");
    this.onPlayCard = Objects.requireNonNull(onPlayCard, "onPlayCard");
    this.playerHandViews = new LinkedHashMap<>();
    this.playerInfoLabels = new LinkedHashMap<>();

    setPadding(new Insets(ROOT_PADDING));
    setAlignment(Pos.TOP_CENTER);
    getStyleClass().add(STYLE_CLASS);

    phaseLabel = new Label();
    phaseLabel.getStyleClass().add("uno-phase-label");

    Label discardTitle = new Label(uiText.getString("table.uno.discard"));
    discardTitle.getStyleClass().add("uno-section-title");
    discardView = new HandView(cardFitWidth);
    VBox discardColumn = new VBox(8, discardTitle, discardView);
    discardColumn.setAlignment(Pos.TOP_CENTER);

    drawPileCardView = new CardView(DRAW_PILE_PLACEHOLDER, cardFitWidth);
    drawPileCardView.setFaceUp(false);
    drawPileCardView.getStyleClass().add(STYLE_DRAW_PILE_CARD);
    drawPileCardView.setMouseTransparent(true);

    drawPileLabel = new Label();
    drawPileLabel.getStyleClass().add("uno-draw-pile-label");

    VBox drawPileColumn = new VBox(8, drawPileCardView, drawPileLabel);
    drawPileColumn.setAlignment(Pos.TOP_CENTER);
    drawPileColumn.getStyleClass().add("uno-draw-pile-column");

    HBox centerRow = new HBox(24, discardColumn, drawPileColumn);
    centerRow.setAlignment(Pos.CENTER);

    Region spacer = new Region();
    VBox.setVgrow(spacer, Priority.ALWAYS);

    VBox playerArea = new VBox(10);
    playerArea.setAlignment(Pos.BOTTOM_CENTER);
    for (String playerId : table.seatOrder()) {
      playerArea.getChildren().add(buildPlayerRow(playerId));
    }

    getChildren().addAll(phaseLabel, centerRow, spacer, playerArea);
  }

  private HBox buildPlayerRow(String playerId) {
    Label info = new Label(playerId);
    info.getStyleClass().add("uno-player-info");
    playerInfoLabels.put(playerId, info);
    HandView hand = new HandView(cardFitWidth);
    playerHandViews.put(playerId, hand);
    HBox row = new HBox(12, info, hand);
    row.setAlignment(Pos.CENTER_LEFT);
    row.getStyleClass().add("uno-player-row");
    return row;
  }

  @Override
  public void refresh(GameTable table) {
    Objects.requireNonNull(table, "table");
    phaseLabel.setText(table.phase().name());

    Hand discard = table.dealerHand();
    if (discard.isEmpty()) {
      discardView.setCards(List.of());
    } else {
      discardView.setCards(List.of(discard.getCard(discard.size() - 1)));
    }

    int stock = table.shoe().size();
    drawPileLabel.setText(uiText.getString("table.uno.drawPile") + ": " + stock);
    boolean showStock = stock > 0;
    drawPileCardView.setVisible(showStock);
    drawPileCardView.setManaged(showStock);

    String active = table.activePlayerId();
    String activeSuffix = uiText.getString("table.uno.activeTurn");
    for (String playerId : table.seatOrder()) {
      HandView hv = playerHandViews.get(playerId);
      if (hv != null) {
        hv.setCards(table.playerHand(playerId).asUnmodifiableList());
        if (playerId.equals(interactivePlayerId)) {
          wirePlayableHand(hv, table);
        }
      }
      Label info = playerInfoLabels.get(playerId);
      if (info != null) {
        info.setText(
            playerId.equals(active) ? playerId + activeSuffix : playerId);
      }
    }
  }

  private void wirePlayableHand(HandView handView, GameTable table) {
    boolean canPlay =
        rules.availableActions(interactivePlayerId, table).contains(ActionType.PLAY_CARD);
    int n = handView.getChildren().size();
    for (int i = 0; i < n; i++) {
      CardView cv = handView.getCardViewAt(i);
      String cardId = cv.getCard().getId();
      if (canPlay) {
        cv.setOnMouseClicked(e -> onPlayCard.accept(cardId));
        cv.setCursor(Cursor.HAND);
        if (!cv.getStyleClass().contains(STYLE_PLAYABLE)) {
          cv.getStyleClass().add(STYLE_PLAYABLE);
        }
      } else {
        cv.setOnMouseClicked(null);
        cv.setCursor(Cursor.DEFAULT);
        cv.getStyleClass().remove(STYLE_PLAYABLE);
      }
    }
  }
}
