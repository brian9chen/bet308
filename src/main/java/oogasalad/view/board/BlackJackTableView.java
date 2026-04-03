package oogasalad.view.board;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.Set;
import javafx.animation.Animation;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import oogasalad.model.data.Card;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.RoundResult;
import oogasalad.model.rules.blackjack.BlackjackRules;
import oogasalad.model.table.RulesTableState;
import oogasalad.view.animation.CardDealAnimator;
import oogasalad.view.animation.CardDealAnimator.DealAnimationConfig;
import oogasalad.view.animation.CardFlipAnimator;
import oogasalad.view.animation.RevealAnimationConfig;
import oogasalad.view.card.CardView;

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
   * When non-null, used to detect all-player bust so dealer reveal animation can be skipped. Optional
   * for tests and callers that do not have rules handy.
   */
  private final BlackjackRules blackjackRules;

  /** Snapshots of last rendered hands for incremental deal animation. */
  private final Map<String, List<Card>> lastPlayerHandSnap = new LinkedHashMap<>();

  private List<Card> lastDealerHandSnap = List.of();
  private boolean dealAnimationsEnabled = true;

  /** Phase from the previous refresh; used to detect PLAYING → RESOLUTION (stand → dealer). */
  private GamePhase lastPhaseSeen;

  private boolean lastHideDealerHole = true;
  private boolean dealerRevealInProgress;
  private Animation activeDealerReveal;

  /** When set, round result labels are applied after dealer reveal choreography finishes. */
  private Map<String, RoundResult> pendingRoundResults;

  /**
   * Builds the scene structure from the table's current seat list. Seat order is fixed for the
   * lifetime of this node; it should match the table you keep refreshing.
   *
   * @param table        source for seat ids; must not be null
   * @param cardFitWidth width for every HandView on the table
   */
  public BlackJackTableView(RulesTableState table, double cardFitWidth) {
    this(table, cardFitWidth, ResourceBundle.getBundle(DEFAULT_UI_BUNDLE), null);
  }

  /**
   * Same as {@link #BlackJackTableView(RulesTableState, double)} with default rules wiring for
   * blackjack bust detection (dealer reveal skip when everyone busts).
   */
  public BlackJackTableView(
      RulesTableState table, double cardFitWidth, BlackjackRules blackjackRules) {
    this(table, cardFitWidth, ResourceBundle.getBundle(DEFAULT_UI_BUNDLE), blackjackRules);
  }

  /**
   * Builds the scene structure from the table's current seat list with localized text.
   *
   * @param table source for seat ids; must not be null
   * @param cardFitWidth width for every HandView on the table
   * @param uiText resource bundle for visible table text
   */
  public BlackJackTableView(RulesTableState table, double cardFitWidth, ResourceBundle uiText) {
    this(table, cardFitWidth, uiText, null);
  }

  /**
   * Full constructor: optional {@link BlackjackRules} enable all-player-bust detection for animation.
   */
  public BlackJackTableView(
      RulesTableState table,
      double cardFitWidth,
      ResourceBundle uiText,
      BlackjackRules blackjackRules) {
    super(ROOT_VERTICAL_SPACING);
    Objects.requireNonNull(table, "table");
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.blackjackRules = blackjackRules;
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
      lastPlayerHandSnap.put(playerId, List.of());
    }

    getChildren().addAll(dealerColumn, spacer, playerArea);
  }

  /**
   * When true (default), newly dealt cards use a staggered peel animation. Disable for tests or
   * headless runs where timelines are unreliable.
   *
   * @param dealAnimationsEnabled whether to animate appended cards
   */
  public void setDealAnimationsEnabled(boolean dealAnimationsEnabled) {
    this.dealAnimationsEnabled = dealAnimationsEnabled;
  }

  public boolean isDealAnimationsEnabled() {
    return dealAnimationsEnabled;
  }

  /**
   * Same as BlackJackTableView(table, default card width).
   */
  public BlackJackTableView(RulesTableState table) {
    this(table, DEFAULT_CARD_FIT_WIDTH, ResourceBundle.getBundle(DEFAULT_UI_BUNDLE), null);
  }

  @Override
  public void refresh(RulesTableState table) {
    GamePhase phase = table.phase();
    boolean hideDealerHoleCard = !DEALER_VISIBLE_PHASES.contains(phase);
    refreshBlackjack(table, hideDealerHoleCard, phase);
  }

  /**
   * Copies hand and chip snapshots from the table into the child HandViews and labels.
   *
   * @param table               current table state; must not be null
   * @param hideDealerHoleCard  when true and the dealer has at least two cards, only the hole card
   *                            renders face down; all other dealer cards are face up
   * @param phase               current table phase (for stand → dealer reveal detection)
   */
  public void refreshBlackjack(RulesTableState table, boolean hideDealerHoleCard, GamePhase phase) {
    Objects.requireNonNull(table, "table");
    Objects.requireNonNull(phase, "phase");
    syncDealerHand(table, hideDealerHoleCard, phase);
    Map<String, RoundResult> results = table.roundResults();
    boolean deferRoundResults = dealerRevealInProgress;
    if (!deferRoundResults) {
      pendingRoundResults = null;
    } else {
      pendingRoundResults = new HashMap<>(results);
    }
    for (String playerId : table.seatOrder()) {
      HandView hv = playerHandViews.get(playerId);
      if (hv != null) {
        syncPlayerHand(playerId, table.playerHand(playerId));
      }
      Label info = playerInfoLabels.get(playerId);
      if (info != null) {
        info.setText(formatPlayerInfo(playerId, table));
      }
      Label resultLabel = playerResultLabels.get(playerId);
      if (resultLabel != null) {
        if (deferRoundResults) {
          updateResultLabel(resultLabel, null);
        } else {
          updateResultLabel(resultLabel, results.get(playerId));
        }
      }
    }
    lastPhaseSeen = phase;
    lastHideDealerHole = hideDealerHoleCard;
  }

  /**
   * Same as {@link #refreshBlackjack(RulesTableState, boolean, GamePhase)} using {@code table.phase()}.
   */
  public void refreshBlackjack(RulesTableState table, boolean hideDealerHoleCard) {
    refreshBlackjack(table, hideDealerHoleCard, table.phase());
  }

  private void syncDealerHand(RulesTableState table, boolean hideHole, GamePhase phase) {
    if (dealerRevealInProgress) {
      return;
    }
    stopDealerRevealAnimation();

    Hand dealerHand = table.dealerHand();
    List<Card> next = snapshotHand(dealerHand);

    boolean allPlayersBust =
        blackjackRules != null && blackjackRules.allPlayersBust(table);

    boolean standToDealerReveal =
        dealAnimationsEnabled
            && !allPlayersBust
            && lastPhaseSeen == GamePhase.PLAYING
            && phase == GamePhase.RESOLUTION
            && lastHideDealerHole
            && !hideHole
            && lastDealerHandSnap.size() >= MIN_DEALER_CARDS_TO_HIDE_HOLE
            && (sameCardSequence(lastDealerHandSnap, next)
                || CardDealAnimator.isPrefixById(lastDealerHandSnap, next));

    if (standToDealerReveal) {
      runDealerStandRevealChoreography(next, hideHole);
      return;
    }

    if (sameCardSequence(lastDealerHandSnap, next)) {
      applyDealerFaceStates(dealerHandView, hideHole, next.size());
      return;
    }
    if (dealAnimationsEnabled && CardDealAnimator.isPrefixById(lastDealerHandSnap, next)) {
      CardDealAnimator.applyHandUpdate(
          dealerHandView, lastDealerHandSnap, next, DealAnimationConfig.DEFAULT);
    } else {
      CardDealAnimator.applyInstant(dealerHandView, next);
    }
    applyDealerFaceStates(dealerHandView, hideHole, next.size());
    lastDealerHandSnap = new ArrayList<>(next);
  }

  /**
   * Pause → flip hole → optional gap → peel each new dealer hit in order. Uses only generic
   * animators so poker can reuse the same building blocks with its own coordinator.
   */
  private void runDealerStandRevealChoreography(List<Card> next, boolean hideHole) {
    dealerRevealInProgress = true;
    RevealAnimationConfig cfg = RevealAnimationConfig.BLACKJACK_DEALER_DEFAULT;
    CardView hole = dealerHandView.getCardViewAt(DEALER_HOLE_CARD_INDEX);
    List<Card> tail = new ArrayList<>(next.subList(lastDealerHandSnap.size(), next.size()));

    PauseTransition pauseAfterStand = new PauseTransition(cfg.pauseAfterStand());
    SequentialTransition flipHole =
        CardFlipAnimator.buildFlipToFaceUp(hole, cfg.holeFlipDuration());
    PauseTransition gapBeforeTail = new PauseTransition(cfg.gapAfterHoleBeforeTail());
    SequentialTransition intro =
        new SequentialTransition(pauseAfterStand, flipHole, gapBeforeTail);
    intro.setOnFinished(
        e -> {
          activeDealerReveal = null;
          if (!tail.isEmpty()) {
            CardDealAnimator.animateAppendPeeling(
                dealerHandView,
                tail,
                cfg.tailPeel(),
                () -> finalizeDealerRevealChoreography(next, hideHole));
          } else {
            finalizeDealerRevealChoreography(next, hideHole);
          }
        });
    activeDealerReveal = intro;
    intro.play();
  }

  private void finalizeDealerRevealChoreography(List<Card> next, boolean hideHole) {
    applyDealerFaceStates(dealerHandView, hideHole, next.size());
    lastDealerHandSnap = new ArrayList<>(next);
    dealerRevealInProgress = false;
    applyPendingRoundResults();
  }

  private void stopDealerRevealAnimation() {
    dealerHandView.stopActiveDealAnimation();
    if (activeDealerReveal != null) {
      activeDealerReveal.stop();
      activeDealerReveal = null;
    }
    dealerRevealInProgress = false;
  }

  private void applyPendingRoundResults() {
    if (pendingRoundResults == null) {
      return;
    }
    Map<String, RoundResult> snapshot = pendingRoundResults;
    pendingRoundResults = null;
    for (var e : playerResultLabels.entrySet()) {
      updateResultLabel(e.getValue(), snapshot.get(e.getKey()));
    }
  }

  private void syncPlayerHand(String playerId, Hand hand) {
    HandView hv = playerHandViews.get(playerId);
    if (hv == null) {
      return;
    }
    List<Card> next = snapshotHand(hand);
    List<Card> prev = lastPlayerHandSnap.getOrDefault(playerId, List.of());
    if (sameCardSequence(prev, next)) {
      return;
    }
    if (dealAnimationsEnabled && CardDealAnimator.isPrefixById(prev, next)) {
      CardDealAnimator.applyHandUpdate(hv, prev, next, DealAnimationConfig.DEFAULT);
    } else {
      CardDealAnimator.applyInstant(hv, next);
    }
    lastPlayerHandSnap.put(playerId, new ArrayList<>(next));
  }

  private static List<Card> snapshotHand(Hand hand) {
    return new ArrayList<>(hand.asUnmodifiableList());
  }

  private static boolean sameCardSequence(List<Card> a, List<Card> b) {
    if (a.size() != b.size()) {
      return false;
    }
    for (int i = 0; i < a.size(); i++) {
      if (!a.get(i).getId().equals(b.get(i).getId())) {
        return false;
      }
    }
    return true;
  }

  private void applyDealerFaceStates(HandView handView, boolean hideHole, int n) {
    for (int i = 0; i < n; i++) {
      boolean faceUp =
          !(hideHole && n >= MIN_DEALER_CARDS_TO_HIDE_HOLE && i == DEALER_HOLE_CARD_INDEX);
      handView.setCardFaceUp(i, faceUp);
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
