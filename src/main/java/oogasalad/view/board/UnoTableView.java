package oogasalad.view.board;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.animation.PauseTransition;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import oogasalad.model.data.Card;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.uno.UnoCardMapper;
import oogasalad.view.animation.UnoCardFlyAnimator;
import oogasalad.view.card.CardView;

/**
 * UNO layout: current phase, top discard card, draw pile (face-down card back + count), and one
 * row per seat with a hand strip. Discard uses {@link GameTable#dealerHand()} per {@link
 * oogasalad.model.table.UnoRulesTableState}.
 *
 * <p>Play and draw actions animate a card flying between the relevant hand, discard, and stock when
 * the table update is a single logical play or draw step.
 *
 * <p>The {@code interactivePlayerId} hand is wired so a click sends {@link ActionType#PLAY_CARD}
 * via {@code onPlayCard} with the card id; legality is enforced by the engine.
 *
 * @author Ashley Ruan
 */
public class UnoTableView extends StackPane implements CardGameTableView {

  private static final double ROOT_SPACING = 14;
  private static final double ROOT_PADDING = 20;
  private static final String STYLE_CLASS = "uno-table-view";
  private static final String STYLE_PLAYABLE = "uno-card-playable";
  private static final String STYLE_DRAW_PILE_CARD = "uno-draw-pile-card";
  private static final Duration FLY_STAGGER = Duration.millis(72);

  /** Placeholder identity so {@link CardView} loads UNO card-back art for the stock. */
  private static final Card DRAW_PILE_PLACEHOLDER =
      new Card(
          "uno_draw_pile__placeholder",
          "wild",
          "wild",
          Map.of(UnoCardMapper.ATTR_UNO_TYPE_ID, "wild_plain"));

  private final VBox contentRoot;
  private final Pane flyLayer;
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

  private UnoSnapshot lastSnapshot;
  private boolean animating;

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
    Objects.requireNonNull(table, "table");
    this.cardFitWidth = cardFitWidth;
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.rules = Objects.requireNonNull(rules, "rules");
    this.interactivePlayerId = Objects.requireNonNull(interactivePlayerId, "interactivePlayerId");
    this.onPlayCard = Objects.requireNonNull(onPlayCard, "onPlayCard");
    this.playerHandViews = new LinkedHashMap<>();
    this.playerInfoLabels = new LinkedHashMap<>();

    getStyleClass().add(STYLE_CLASS);

    flyLayer = new Pane();
    flyLayer.setMouseTransparent(true);
    flyLayer.setPickOnBounds(false);

    contentRoot = new VBox(ROOT_SPACING);
    contentRoot.setPadding(new Insets(ROOT_PADDING));
    contentRoot.setAlignment(Pos.TOP_CENTER);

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

    contentRoot.getChildren().addAll(phaseLabel, centerRow, spacer, playerArea);
    getChildren().addAll(contentRoot, flyLayer);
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
    if (lastSnapshot == null || phaseOrSeatStructureChanged(lastSnapshot, table)) {
      applyFullSnapshot(table);
      lastSnapshot = UnoSnapshot.capture(table);
      return;
    }
    if (animating) {
      applyFullSnapshot(table);
      lastSnapshot = UnoSnapshot.capture(table);
      return;
    }
    Optional<PlayInfo> play = detectPlay(lastSnapshot, table);
    if (play.isPresent()) {
      runPlayAnimation(play.get(), table);
      return;
    }
    Optional<DrawInfo> draw = detectDraw(lastSnapshot, table);
    if (draw.isPresent()) {
      runDrawAnimation(draw.get(), table);
      return;
    }
    applyFullSnapshot(table);
    lastSnapshot = UnoSnapshot.capture(table);
  }

  private static boolean phaseOrSeatStructureChanged(UnoSnapshot prev, GameTable next) {
    if (prev.phase() != next.phase()) {
      return true;
    }
    return !prev.seatOrder().equals(next.seatOrder());
  }

  private void runPlayAnimation(PlayInfo info, GameTable newTable) {
    HandView hv = playerHandViews.get(info.playerId());
    CardView source = hv != null ? findCardViewById(hv, info.cardId()) : null;
    Card top = topDiscard(newTable);
    if (source == null || top == null || !top.getId().equals(info.cardId())) {
      applyFullSnapshot(newTable);
      lastSnapshot = UnoSnapshot.capture(newTable);
      return;
    }
    animating = true;
    source.setOpacity(0);
    Bounds srcScene = source.localToScene(source.getBoundsInLocal());
    Bounds dstScene = discardView.localToScene(discardView.getBoundsInLocal());
    UnoCardFlyAnimator.fly(
        flyLayer,
        top,
        true,
        cardFitWidth,
        srcScene,
        dstScene,
        UnoCardFlyAnimator.DEFAULT_DURATION,
        () -> {
          animating = false;
          applyFullSnapshot(newTable);
          lastSnapshot = UnoSnapshot.capture(newTable);
        });
  }

  private void runDrawAnimation(DrawInfo info, GameTable newTable) {
    animating = true;
    List<Card> drawn = info.drawnCards();
    Bounds srcScene = drawPileCardView.localToScene(drawPileCardView.getBoundsInLocal());
    HandView hv = playerHandViews.get(info.playerId());
    if (hv == null || drawn.isEmpty()) {
      animating = false;
      applyFullSnapshot(newTable);
      lastSnapshot = UnoSnapshot.capture(newTable);
      return;
    }
    Bounds dstScene = hv.localToScene(hv.getBoundsInLocal());
    runDrawChain(info.playerId(), drawn, 0, newTable, srcScene, dstScene);
  }

  private void runDrawChain(
      String playerId, List<Card> drawn, int index, GameTable newTable, Bounds srcScene, Bounds dstScene) {
    if (index >= drawn.size()) {
      animating = false;
      applyFullSnapshot(newTable);
      lastSnapshot = UnoSnapshot.capture(newTable);
      return;
    }
    Card c = drawn.get(index);
    UnoCardFlyAnimator.fly(
        flyLayer,
        c,
        false,
        cardFitWidth,
        srcScene,
        dstScene,
        UnoCardFlyAnimator.DEFAULT_DURATION,
        () -> {
          if (index + 1 < drawn.size()) {
            PauseTransition pause = new PauseTransition(FLY_STAGGER);
            pause.setOnFinished(
                e -> runDrawChain(playerId, drawn, index + 1, newTable, srcScene, dstScene));
            pause.play();
          } else {
            runDrawChain(playerId, drawn, index + 1, newTable, srcScene, dstScene);
          }
        });
  }

  private void applyFullSnapshot(GameTable table) {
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
        info.setText(playerId.equals(active) ? playerId + activeSuffix : playerId);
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
      cv.setOpacity(1);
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

  private static CardView findCardViewById(HandView hv, String cardId) {
    int n = hv.getChildren().size();
    for (int i = 0; i < n; i++) {
      CardView cv = hv.getCardViewAt(i);
      if (cv.getCard().getId().equals(cardId)) {
        return cv;
      }
    }
    return null;
  }

  private static Card topDiscard(GameTable table) {
    Hand h = table.dealerHand();
    if (h.isEmpty()) {
      return null;
    }
    return h.getCard(h.size() - 1);
  }

  private static Optional<PlayInfo> detectPlay(UnoSnapshot prev, GameTable next) {
    Hand discard = next.dealerHand();
    if (discard.isEmpty()) {
      return Optional.empty();
    }
    String newTop = discard.getCard(discard.size() - 1).getId();
    String oldTop = prev.topDiscardId();
    if (newTop.equals(oldTop)) {
      return Optional.empty();
    }
    for (String pid : next.seatOrder()) {
      List<String> before = prev.handIds().get(pid);
      List<String> after = UnoSnapshot.ids(next.playerHand(pid));
      if (before == null) {
        continue;
      }
      if (before.size() != after.size() + 1) {
        continue;
      }
      String removed = findSingletonRemoved(before, after);
      if (removed != null && removed.equals(newTop)) {
        return Optional.of(new PlayInfo(pid, newTop));
      }
    }
    return Optional.empty();
  }

  private static Optional<DrawInfo> detectDraw(UnoSnapshot prev, GameTable next) {
    int stockDrop = prev.stockSize() - next.shoe().size();
    if (stockDrop <= 0) {
      return Optional.empty();
    }
    for (String pid : next.seatOrder()) {
      List<String> pPrev = prev.handIds().get(pid);
      if (pPrev == null || pPrev.isEmpty()) {
        continue;
      }
      Hand hand = next.playerHand(pid);
      List<Card> cards = hand.asUnmodifiableList();
      List<String> pNext = UnoSnapshot.ids(hand);
      if (!strictPrefixIds(pPrev, pNext)) {
        continue;
      }
      int delta = pNext.size() - pPrev.size();
      if (delta <= 0 || delta != stockDrop) {
        continue;
      }
      List<Card> tail = new ArrayList<>();
      for (int i = pPrev.size(); i < cards.size(); i++) {
        tail.add(cards.get(i));
      }
      return Optional.of(new DrawInfo(pid, tail));
    }
    return Optional.empty();
  }

  private static boolean strictPrefixIds(List<String> prefix, List<String> full) {
    if (prefix.size() > full.size()) {
      return false;
    }
    for (int i = 0; i < prefix.size(); i++) {
      if (!prefix.get(i).equals(full.get(i))) {
        return false;
      }
    }
    return true;
  }

  private static String findSingletonRemoved(List<String> before, List<String> after) {
    Map<String, Integer> counts = new HashMap<>();
    for (String id : before) {
      counts.merge(id, 1, Integer::sum);
    }
    for (String id : after) {
      counts.merge(id, -1, Integer::sum);
    }
    for (Map.Entry<String, Integer> e : counts.entrySet()) {
      if (e.getValue() == 1) {
        return e.getKey();
      }
    }
    return null;
  }

  private record PlayInfo(String playerId, String cardId) {}

  private record DrawInfo(String playerId, List<Card> drawnCards) {}

  private record UnoSnapshot(
      GamePhase phase, List<String> seatOrder, Map<String, List<String>> handIds, String topDiscardId, int stockSize) {

    static UnoSnapshot capture(GameTable t) {
      Map<String, List<String>> m = new LinkedHashMap<>();
      for (String pid : t.seatOrder()) {
        m.put(pid, ids(t.playerHand(pid)));
      }
      Hand d = t.dealerHand();
      String top = d.isEmpty() ? null : d.getCard(d.size() - 1).getId();
      return new UnoSnapshot(t.phase(), List.copyOf(t.seatOrder()), m, top, t.shoe().size());
    }

    static List<String> ids(Hand hand) {
      return hand.asUnmodifiableList().stream().map(Card::getId).toList();
    }
  }
}
