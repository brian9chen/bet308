package oogasalad.view.board;

import java.util.HashMap;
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
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import oogasalad.view.audio.CardMovementSoundTracker;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.data.Card;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.model.runtime.ZoneState;

/**
 * Poker-oriented table for authored {@link GameState} (e.g. {@code data/games/poker.json}): human
 * at the bottom, opponents in a band above, community cards and pot centered. Layout follows the
 * rules-engine poker table inspiration but binds to zones {@code communityCards} and {@code hand_*}
 * plus pools and {@code dealerButtonIndex}.
 *
 * @author Brian Chen
 */
public class PokerTableView extends VBox implements GameStateRefreshable {

  private static final double ROOT_SPACING = 10;
  private static final double ROOT_PADDING = 14;
  private static final double COMMUNITY_SPACING = 6;
  private static final double OPPONENT_AREA_SPACING = 8;
  private static final double OPPONENT_ROW_HGAP = 16;
  private static final double PLAYER_ROW_SPACING = 12;
  private static final double OPPONENT_CARD_FIT_WIDTH = 48;
  private static final int DEALER_BUTTON_SIZE = 24;

  private static final String STYLE_POKER_TABLE = "poker-table-view";
  private static final String STYLE_TABLE_ALIAS = "table-view";
  private static final String STYLE_COMMUNITY_LABEL = "community-title";
  private static final String STYLE_POT_LABEL = "pool-label";
  private static final String STYLE_PLAYER_AREA = "player-area";
  private static final String STYLE_PLAYER_INFO = "player-table-info";
  private static final String STYLE_PLAYER_ROW = "player-table-row";
  private static final String STYLE_RESULT_LABEL = "round-result-label";
  private static final String STYLE_DEALER_BUTTON = "dealer-button";
  private static final String STYLE_ACTIVE_HAND = "poker-hand-active";
  private static final String STYLE_OPPONENT_SEAT = "opponent-seat";
  private static final String STYLE_POT_BLOCK = "poker-pot-block";
  private static final String STYLE_POT_SUB = "poker-pot-sub";
  private static final String STYLE_SEAT_BET = "poker-seat-bet";

  private final double humanCardWidth;
  private final String viewerPlayerId;
  private final ResourceBundle uiText;
  private final String handZonePrefix;
  private final String communityZoneId;

  private HandView communityCardsView;
  private Label potCommittedLabel;
  private Label potRoundLabel;
  private Label turnIndicatorLabel;
  private Label drawPileLabel;

  private final Map<String, HandView> playerHandViews = new LinkedHashMap<>();
  private final Map<String, Label> playerInfoLabels = new LinkedHashMap<>();
  private final Map<String, Label> playerResultLabels = new LinkedHashMap<>();
  private final Map<String, Label> dealerButtons = new LinkedHashMap<>();
  private final Map<String, Label> playerBetLabels = new LinkedHashMap<>();
  private final CardMovementSoundTracker cardMovementSounds = new CardMovementSoundTracker();

  /**
   * @param gameState initial snapshot (for layout; call {@link #refresh(GameState)} on updates)
   * @param humanCardWidth   card width for the human seat
   * @param uiText           localized labels
   * @param viewerPlayerId   local player id (hole cards always visible to this seat)
   * @param handZoneId       per-player hand zone id from the game JSON (e.g. {@code hand})
   * @param communityZoneId  shared community zone id (e.g. {@code communityCards})
   */
  public PokerTableView(
      GameState gameState,
      double humanCardWidth,
      ResourceBundle uiText,
      String viewerPlayerId,
      String handZoneId,
      String communityZoneId) {
    super(ROOT_SPACING);
    Objects.requireNonNull(gameState, "gameState");
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.humanCardWidth = humanCardWidth;
    this.viewerPlayerId = Objects.requireNonNull(viewerPlayerId, "viewerPlayerId");
    this.handZonePrefix = Objects.requireNonNull(handZoneId, "handZoneId") + "_";
    this.communityZoneId = Objects.requireNonNull(communityZoneId, "communityZoneId");

    setPadding(new Insets(ROOT_PADDING));
    setAlignment(Pos.TOP_CENTER);
    getStyleClass().addAll(STYLE_POKER_TABLE, STYLE_TABLE_ALIAS);

    List<String> opponents =
        gameState.turnOrder().stream().filter(id -> !id.equals(viewerPlayerId)).toList();

    FlowPane opponentArea = buildOpponentArea(opponents);
    VBox communityColumn = buildCommunityColumn();
    Region spacer = new Region();
    VBox.setVgrow(spacer, Priority.ALWAYS);
    HBox humanRow = buildHumanRow(viewerPlayerId);

    getChildren().addAll(opponentArea, communityColumn, spacer, humanRow);
    refresh(gameState);
  }

  /**
   * Convenience constructor using {@code hand} and {@code communityCards} zone ids from
   * {@code data/games/poker.json}.
   */
  public PokerTableView(GameState gameState, double humanCardWidth, ResourceBundle uiText,
      String viewerPlayerId) {
    this(gameState, humanCardWidth, uiText, viewerPlayerId, "hand", "communityCards");
  }

  /**
   * Refreshes community cards, each seat, pot (main pool vs this betting round), turn highlight on
   * the acting hand, and chrome.
   */
  public void refresh(GameState gameState) {
    Objects.requireNonNull(gameState, "gameState");
    Map<String, ZoneDefinition> zoneDefs = gameState.definition().zones();

    refreshZoneHand(
        gameState, communityZoneId, communityCardsView, null, zoneDefs, humanCardWidth);

    for (String playerId : gameState.turnOrder()) {
      HandView hv = playerHandViews.get(playerId);
      if (hv != null) {
        PlayerState ps = gameState.player(playerId);
        boolean foldedOpponent = !ps.isActive() && !viewerPlayerId.equals(playerId);
        if (foldedOpponent) {
          hv.getChildren().clear();
        } else {
          String zoneId = handZonePrefix + playerId;
          double cw =
              viewerPlayerId.equals(playerId) ? humanCardWidth : OPPONENT_CARD_FIT_WIDTH;
          if (gameState.hasZone(zoneId)) {
            refreshZoneHand(gameState, zoneId, hv, playerId, zoneDefs, cw);
          } else {
            hv.getChildren().clear();
          }
        }
      }
      refreshPlayerInfo(playerId, gameState);
      refreshSeatBettingLabel(playerId, gameState);
      refreshResultLabel(playerId, gameState);
      refreshDealerButton(playerId, gameState);
      refreshActiveHighlight(playerId, gameState);
    }

    int poolTotal = 0;
    for (var e : gameState.pools().entrySet()) {
      poolTotal += e.getValue();
    }
    int streetBets = 0;
    for (PlayerState ps : gameState.players().values()) {
      streetBets += ps.currentBet();
    }
    potCommittedLabel.setText(
        uiText.getString("table.potCommitted") + ": $" + poolTotal);
    if (streetBets > 0) {
      potRoundLabel.setText(
          uiText.getString("table.potThisRound") + ": $" + streetBets);
      potRoundLabel.setVisible(true);
      potRoundLabel.setManaged(true);
    } else {
      potRoundLabel.setVisible(false);
      potRoundLabel.setManaged(false);
    }

    if (drawPileLabel != null) {
      if (gameState.hasZone("drawPile")) {
        drawPileLabel.setText(
            uiText.getString("table.drawPile") + ": " + gameState.zone("drawPile").size());
        drawPileLabel.setVisible(true);
        drawPileLabel.setManaged(true);
      } else {
        drawPileLabel.setVisible(false);
        drawPileLabel.setManaged(false);
      }
    }

    refreshTurnIndicator(gameState);

    cardMovementSounds.onStateRendered(gameState);
  }

  private void refreshTurnIndicator(GameState gameState) {
    String active = gameState.activePlayerId();
    if (active != null && !active.isEmpty()) {
      boolean isYou = active.equals(viewerPlayerId);
      turnIndicatorLabel.setText(
          isYou
              ? uiText.getString("table.turn.yourTurn")
              : String.format(uiText.getString("table.turn.playerTurn"), active));
      turnIndicatorLabel.setVisible(true);
      turnIndicatorLabel.setManaged(true);
    } else {
      turnIndicatorLabel.setVisible(false);
      turnIndicatorLabel.setManaged(false);
    }
  }

  private VBox buildCommunityColumn() {
    VBox col = new VBox(COMMUNITY_SPACING);
    col.setAlignment(Pos.TOP_CENTER);
    turnIndicatorLabel = new Label();
    turnIndicatorLabel.getStyleClass().add("turn-indicator");
    turnIndicatorLabel.setVisible(false);
    turnIndicatorLabel.setManaged(false);

    Label title = new Label(uiText.getString("table.community"));
    title.getStyleClass().add(STYLE_COMMUNITY_LABEL);
    communityCardsView = new HandView(humanCardWidth);
    potCommittedLabel = new Label(uiText.getString("table.potCommitted") + ": $0");
    potCommittedLabel.getStyleClass().add(STYLE_POT_LABEL);
    potRoundLabel = new Label();
    potRoundLabel.getStyleClass().add(STYLE_POT_SUB);
    potRoundLabel.setVisible(false);
    potRoundLabel.setManaged(false);
    VBox potBlock = new VBox(2, potCommittedLabel, potRoundLabel);
    potBlock.setAlignment(Pos.TOP_CENTER);
    potBlock.getStyleClass().add(STYLE_POT_BLOCK);

    col.getChildren().addAll(turnIndicatorLabel, title, communityCardsView, potBlock);
    drawPileLabel = new Label();
    drawPileLabel.getStyleClass().add("dealer-title");
    col.getChildren().add(drawPileLabel);
    return col;
  }

  private FlowPane buildOpponentArea(List<String> opponents) {
    FlowPane area = new FlowPane(OPPONENT_ROW_HGAP, OPPONENT_AREA_SPACING);
    area.setAlignment(Pos.TOP_CENTER);
    area.getStyleClass().add(STYLE_PLAYER_AREA);
    for (String opponentId : opponents) {
      area.getChildren().add(buildOpponentSeat(opponentId));
    }
    return area;
  }

  private VBox buildOpponentSeat(String playerId) {
    Label info = createPlaceholderInfo(playerId);
    HandView hand = new HandView(OPPONENT_CARD_FIT_WIDTH);
    playerHandViews.put(playerId, hand);

    Label dealerBtn = createDealerButton(playerId);
    Label resultLabel = createResultLabel(playerId);
    Label betLabel = createBetLabel(playerId);

    HBox topRow = new HBox(6, dealerBtn, info);
    topRow.setAlignment(Pos.CENTER);

    VBox seat = new VBox(4, topRow, betLabel, hand, resultLabel);
    seat.setAlignment(Pos.TOP_CENTER);
    seat.setPadding(new Insets(6));
    seat.getStyleClass().addAll(STYLE_PLAYER_ROW, STYLE_OPPONENT_SEAT);
    return seat;
  }

  private HBox buildHumanRow(String playerId) {
    Label info = createPlaceholderInfo(playerId);
    HandView hand = new HandView(humanCardWidth);
    playerHandViews.put(playerId, hand);

    Label dealerBtn = createDealerButton(playerId);
    Label resultLabel = createResultLabel(playerId);
    Label betLabel = createBetLabel(playerId);

    HBox cardsAndChrome = new HBox(PLAYER_ROW_SPACING, hand, betLabel, resultLabel);
    cardsAndChrome.setAlignment(Pos.CENTER);
    HBox row = new HBox(PLAYER_ROW_SPACING, dealerBtn, info, cardsAndChrome);
    row.setAlignment(Pos.CENTER);
    row.setPadding(new Insets(8, 12, 8, 12));
    row.getStyleClass().add(STYLE_PLAYER_ROW);
    return row;
  }

  private Label createPlaceholderInfo(String playerId) {
    Label info = new Label(playerId);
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
    Label btn = new Label(uiText.getString("table.dealerButton"));
    btn.getStyleClass().add(STYLE_DEALER_BUTTON);
    btn.setMinSize(DEALER_BUTTON_SIZE, DEALER_BUTTON_SIZE);
    btn.setMaxSize(DEALER_BUTTON_SIZE, DEALER_BUTTON_SIZE);
    btn.setAlignment(Pos.CENTER);
    btn.setVisible(false);
    btn.setManaged(false);
    dealerButtons.put(playerId, btn);
    return btn;
  }

  private Label createBetLabel(String playerId) {
    Label label = new Label();
    label.getStyleClass().add(STYLE_SEAT_BET);
    playerBetLabels.put(playerId, label);
    return label;
  }

  private void refreshZoneHand(
      GameState gameState,
      String zoneId,
      HandView hv,
      String ownerPlayerId,
      Map<String, ZoneDefinition> zoneDefs,
      double cardWidth) {
    hv.getChildren().clear();
    if (!gameState.hasZone(zoneId)) {
      return;
    }
    ZoneState zone = gameState.zone(zoneId);
    boolean ownerOnly = isOwnerOnly(zoneId, zoneDefs, ownerPlayerId);

    for (CardInstance ci : zone.cards()) {
      Card card = toCard(ci, gameState);
      oogasalad.view.card.CardView cv = new oogasalad.view.card.CardView(card, cardWidth);
      cv.setFaceUp(resolveVisibility(ci, ownerOnly, ownerPlayerId));
      hv.getChildren().add(cv);
    }
  }

  private boolean isOwnerOnly(
      String zoneId, Map<String, ZoneDefinition> zoneDefs, String ownerPlayerId) {
    if (ownerPlayerId == null) {
      return false;
    }
    for (ZoneDefinition zd : zoneDefs.values()) {
      if (zd.perPlayer() && zoneId.startsWith(zd.id() + "_")) {
        return "ownerOnly".equals(zd.visibility().get("default"));
      }
    }
    return false;
  }

  private boolean resolveVisibility(CardInstance ci, boolean ownerOnly, String owner) {
    if (!ownerOnly) {
      return ci.isFaceUp();
    }
    if (viewerPlayerId != null && viewerPlayerId.equals(owner)) {
      return true;
    }
    return ci.isFaceUp();
  }

  private Card toCard(CardInstance ci, GameState state) {
    CardTemplate template = state.getCardTemplate(ci.cardTypeId());
    if (template == null) {
      String unknown = uiText.getString("common.unknown");
      return new Card(ci.instanceId(), unknown, unknown, null);
    }
    Map<String, Object> attrs = new HashMap<>();
    attrs.put("faceUp", ci.isFaceUp());
    attrs.put("instanceId", ci.instanceId());
    return new Card(ci.cardTypeId(), template.suit(), template.rank(), attrs);
  }

  private void refreshPlayerInfo(String playerId, GameState gameState) {
    Label info = playerInfoLabels.get(playerId);
    if (info != null) {
      info.setText(formatPlayerInfo(gameState.player(playerId)));
    }
  }

  /**
   * Shows fold, check, or chip commitment (blinds, call, bet) in front of the seat.
   */
  private void refreshSeatBettingLabel(String playerId, GameState gameState) {
    Label label = playerBetLabels.get(playerId);
    if (label == null) {
      return;
    }
    PlayerState ps = gameState.player(playerId);
    GameState.SeatBettingAction lastAction = gameState.seatBettingAction(playerId);

    String text;
    if (!ps.isActive()) {
      text = uiText.getString("action.fold");
    } else if (lastAction != null) {
      text =
          switch (lastAction.kind()) {
            case "fold" -> uiText.getString("action.fold");
            case "check" -> uiText.getString("action.check");
            case "bet" -> {
              int amt = lastAction.amount() != null ? lastAction.amount() : ps.currentBet();
              yield uiText.getString("table.betPrefix") + "$" + amt;
            }
            default -> "";
          };
    } else if (ps.currentBet() > 0) {
      text = uiText.getString("table.betPrefix") + "$" + ps.currentBet();
    } else {
      text = "";
    }
    label.setText(text);
  }

  private void refreshResultLabel(String playerId, GameState gameState) {
    Label lbl = playerResultLabels.get(playerId);
    if (lbl == null) {
      return;
    }
    String result = gameState.roundResults().get(playerId);
    if (result == null) {
      lbl.setVisible(false);
      lbl.setManaged(false);
      return;
    }
    lbl.setText(result);
    lbl.setVisible(true);
    lbl.setManaged(true);
    lbl.getStyleClass().removeAll("result-win", "result-lose", "result-push");
    lbl.getStyleClass().add(
        "WIN".equals(result) ? "result-win"
            : "LOSE".equals(result) ? "result-lose" : "result-push");
  }

  private void refreshDealerButton(String playerId, GameState gameState) {
    Label btn = dealerButtons.get(playerId);
    if (btn == null) {
      return;
    }
    Object dealerIdx = gameState.getVariable("dealerButtonIndex");
    int dealerButtonIndex = dealerIdx instanceof Number n ? n.intValue() : -1;
    List<String> order = gameState.turnOrder();
    int seatIdx = order.indexOf(playerId);
    boolean isDealer =
        dealerButtonIndex >= 0 && !order.isEmpty() && seatIdx == (dealerButtonIndex % order.size());
    btn.setVisible(isDealer);
    btn.setManaged(isDealer);
  }

  private void refreshActiveHighlight(String playerId, GameState gameState) {
    HandView hand = playerHandViews.get(playerId);
    if (hand == null) {
      return;
    }
    String active = gameState.activePlayerId();
    boolean isTurn = active != null && playerId.equals(active);
    hand.getStyleClass().remove(STYLE_ACTIVE_HAND);
    if (isTurn) {
      hand.getStyleClass().add(STYLE_ACTIVE_HAND);
    }
  }

  private String formatPlayerInfo(PlayerState ps) {
    StringBuilder sb = new StringBuilder(ps.playerId());
    if (ps.score() > 0) {
      sb.append("  ").append(uiText.getString("table.scorePrefix")).append(": ").append(ps.score());
    }
    sb.append(" |  ")
        .append(uiText.getString("table.chipsPrefix"))
        .append(" $")
        .append(ps.balance());
    return sb.toString();
  }
}
