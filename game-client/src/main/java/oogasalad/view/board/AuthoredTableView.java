package oogasalad.view.board;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.authoring.profile.TableLayout;
import oogasalad.model.data.Card;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.model.runtime.ZoneState;
import oogasalad.model.runtime.battle.BattleCardState;
import oogasalad.model.runtime.battle.BattleRoster;
import oogasalad.model.runtime.battle.StatusEffect;
import oogasalad.view.audio.CardMovementSoundTracker;

/**
 * Generic table view that renders any authored game's zones without assuming a specific game
 * layout. Spatial arrangement is delegated to a {@link SeatLayoutStrategy} (rows vs poker-ring)
 * and pot/pool rendering to a {@link PotDisplay} strategy. Both are picked from
 * {@link GameMeta#tableLayout()} via {@link #forLayout(TableLayout, GameState, double,
 * ResourceBundle, String)}.
 *
 * <p>Behaviours rendered for every layout: shared zones, per-player rows with dealer button, info,
 * bets, results, fold indication, active-player highlighting, turn indicator, draw pile readout,
 * card-movement sounds.
 *
 * @author Michael Lei
 * @author Lydia Jung
 * @author Andrew Li
 */
public class AuthoredTableView extends VBox implements GameStateRefreshable {

  private static final double VERTICAL_SPACING = 12;
  private static final double PADDING = 20;
  private static final double ZONE_SPACING = 8;
  private static final int DEALER_BUTTON_SIZE = 24;
  private static final String STYLE_ACTIVE_HAND = "poker-hand-active";
  private static final String VISIBILITY_FACE_UP = "faceup";
  private static final String VISIBILITY_FACE_DOWN = "facedown";
  private static final String VISIBILITY_OWNER_ONLY = "owneronly";

  private final double cardFitWidth;
  private final double opponentCardFitWidth;
  private final String viewerPlayerId;
  private final ResourceBundle uiText;
  private final SeatLayoutStrategy seatLayout;
  private final PotDisplay potDisplay;

  private final Map<String, String> zoneOwners = new LinkedHashMap<>();
  private final Map<String, HandView> zoneHandViews = new LinkedHashMap<>();
  private final Map<String, Label> playerInfoLabels = new LinkedHashMap<>();
  private final Map<String, Label> playerResultLabels = new LinkedHashMap<>();
  private final Map<String, Label> playerBetLabels = new LinkedHashMap<>();
  private final Map<String, Label> dealerButtons = new LinkedHashMap<>();
  private final Map<String, Pane> playerRowContainers = new LinkedHashMap<>();
  private final Map<String, HandView> perPlayerHandViews = new LinkedHashMap<>();

  private final VBox sharedHeader = new VBox(ZONE_SPACING);
  private final VBox sharedZones = new VBox(ZONE_SPACING);
  private Label drawPileLabel;
  private Label turnIndicatorLabel;
  private final CardMovementSoundTracker cardMovementSounds = new CardMovementSoundTracker();

  /**
   * Picks the appropriate strategies for the requested {@link TableLayout} and constructs the
   * view. Centralizes the {@code TableLayout → strategies} mapping so call sites only need to read
   * {@code definition.meta().tableLayout()}.
   */
  public static AuthoredTableView forLayout(
      TableLayout layout,
      GameState gameState,
      double cardFitWidth,
      ResourceBundle uiText,
      String viewerPlayerId) {
    SeatLayoutStrategy seat;
    PotDisplay pot;
    switch (layout) {
      case POKER_RING -> {
        seat = new PokerRingSeatLayout();
        pot = new SplitPotDisplay(gameState, uiText);
      }
      case BATTLE_GRID -> {
        seat = new BattleGridSeatLayout();
        pot = new PlainPoolDisplay(gameState, uiText);
      }
      case ROWS -> {
        seat = new RowsSeatLayout();
        pot = new PlainPoolDisplay(gameState, uiText);
      }
      default -> {
        seat = new RowsSeatLayout();
        pot = new PlainPoolDisplay(gameState, uiText);
      }
    }
    return new AuthoredTableView(
        gameState, cardFitWidth, viewerPlayerId, uiText, seat, pot);
  }

  /**
   * @param gameState   current game state
   * @param cardFitWidth card render width for the viewer's seat
   * @param viewerPlayerId the local/active player whose own cards are always visible
   * @param uiText      localized labels (poker-style strings consumed by {@link SplitPotDisplay})
   * @param seatLayout  strategy that arranges shared and per-player areas
   * @param potDisplay  strategy that renders the pot/pool readout
   */
  public AuthoredTableView(
      GameState gameState,
      double cardFitWidth,
      String viewerPlayerId,
      ResourceBundle uiText,
      SeatLayoutStrategy seatLayout,
      PotDisplay potDisplay) {
    super(VERTICAL_SPACING);
    Objects.requireNonNull(gameState, "gameState");
    this.cardFitWidth = cardFitWidth;
    this.viewerPlayerId = Objects.requireNonNull(viewerPlayerId, "viewerPlayerId");
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.seatLayout = Objects.requireNonNull(seatLayout, "seatLayout");
    this.potDisplay = Objects.requireNonNull(potDisplay, "potDisplay");
    this.opponentCardFitWidth = seatLayout.opponentCardFitWidth(cardFitWidth);

    setPadding(new Insets(PADDING));
    setAlignment(Pos.TOP_CENTER);
    getStyleClass().addAll("table-view", "authored-table-view");

    buildSharedHeader();
    buildSharedZoneArea(gameState);
    LinkedHashMap<String, Pane> playerRows = buildPlayerRows(gameState);

    seatLayout.assemble(this, sharedHeader, sharedZones, potDisplay, playerRows, viewerPlayerId);
    refresh(gameState);
  }

  /** Refreshes all zone hand views, pot, labels, and seat indicators from the current state. */
  @Override
  public void refresh(GameState gameState) {
    Map<String, ZoneDefinition> zoneDefs = gameState.definition().zones();

    for (Map.Entry<String, HandView> entry : zoneHandViews.entrySet()) {
      String zoneId = entry.getKey();
      HandView hv = entry.getValue();
      if (!gameState.hasZone(zoneId)) {
        continue;
      }
      String owner = zoneOwners.get(zoneId);
      double width = owner != null && !owner.equals(viewerPlayerId)
          ? opponentCardFitWidth
          : cardFitWidth;
      refreshZoneHand(gameState, zoneId, hv, owner, zoneDefs, width);
    }

    potDisplay.refresh(gameState);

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

    String activePlayer = gameState.activePlayerId();
    Object dealerIdx = gameState.getVariable("dealerButtonIndex");
    int dealerButtonIndex = dealerIdx instanceof Number n ? n.intValue() : -1;
    List<String> turnOrder = gameState.turnOrder();

    for (String playerId : turnOrder) {
      PlayerState ps = gameState.player(playerId);
      refreshPlayerInfo(playerId, ps, gameState);
      refreshSeatBettingLabel(playerId, gameState);
      refreshDealerButton(playerId, dealerButtonIndex, turnOrder);
      refreshActiveHighlight(playerId, activePlayer);
      refreshFoldedOpponentHand(playerId, ps);
    }

    refreshTurnIndicator(activePlayer);
    refreshResults(gameState.roundResults());

    cardMovementSounds.onStateRendered(gameState);
  }

  private void buildSharedHeader() {
    sharedHeader.setAlignment(Pos.TOP_CENTER);
    turnIndicatorLabel = new Label();
    turnIndicatorLabel.getStyleClass().add("turn-indicator");
    turnIndicatorLabel.setVisible(false);
    turnIndicatorLabel.setManaged(false);
    sharedHeader.getChildren().add(turnIndicatorLabel);
  }

  private void buildSharedZoneArea(GameState gameState) {
    sharedZones.setAlignment(Pos.TOP_CENTER);

    if (gameState.hasZone("drawPile")) {
      drawPileLabel = new Label(
          uiText.getString("table.drawPile") + ": " + gameState.zone("drawPile").size());
      drawPileLabel.getStyleClass().add("dealer-title");
      sharedZones.getChildren().add(drawPileLabel);
    }

    Map<String, ZoneDefinition> zoneDefs = gameState.definition().zones();
    for (Map.Entry<String, ZoneDefinition> entry : zoneDefs.entrySet()) {
      ZoneDefinition zd = entry.getValue();
      if (!zd.perPlayer() && !"drawPile".equals(zd.id())) {
        HandView hv = new HandView(cardFitWidth);
        zoneHandViews.put(zd.id(), hv);

        Label zoneLabel = new Label(formatZoneName(zd.id()));
        zoneLabel.getStyleClass().add("dealer-title");

        VBox zoneBox = new VBox(4, zoneLabel, hv);
        zoneBox.setAlignment(Pos.TOP_CENTER);
        sharedZones.getChildren().add(zoneBox);
      }
    }
  }

  private LinkedHashMap<String, Pane> buildPlayerRows(GameState gameState) {
    Map<String, ZoneDefinition> zoneDefs = gameState.definition().zones();
    LinkedHashMap<String, Pane> rows = new LinkedHashMap<>();
    for (String playerId : gameState.turnOrder()) {
      rows.put(playerId, buildPlayerRow(playerId, gameState, zoneDefs));
    }
    return rows;
  }

  private HBox buildPlayerRow(
      String playerId, GameState gameState, Map<String, ZoneDefinition> zoneDefs) {
    PlayerState ps = gameState.player(playerId);
    boolean isViewer = playerId.equals(viewerPlayerId);
    double seatCardWidth = isViewer ? cardFitWidth : opponentCardFitWidth;

    Label dealerBtn = new Label(uiText.containsKey("table.dealerButton")
        ? uiText.getString("table.dealerButton") : "D");
    dealerBtn.getStyleClass().add("dealer-button");
    dealerBtn.setMinSize(DEALER_BUTTON_SIZE, DEALER_BUTTON_SIZE);
    dealerBtn.setMaxSize(DEALER_BUTTON_SIZE, DEALER_BUTTON_SIZE);
    dealerBtn.setAlignment(Pos.CENTER);
    dealerBtn.setVisible(false);
    dealerBtn.setManaged(false);
    dealerButtons.put(playerId, dealerBtn);

    Label info = new Label(formatPlayerInfo(ps, gameState));
    info.getStyleClass().add("player-table-info");
    playerInfoLabels.put(playerId, info);

    Label betLabel = new Label();
    betLabel.getStyleClass().add("bet-display");
    playerBetLabels.put(playerId, betLabel);

    Label resultLabel = new Label();
    resultLabel.getStyleClass().add("round-result-label");
    resultLabel.setVisible(false);
    resultLabel.setManaged(false);
    playerResultLabels.put(playerId, resultLabel);

    HBox row = new HBox(ZONE_SPACING, dealerBtn, info);
    row.setAlignment(Pos.CENTER_LEFT);
    row.getStyleClass().add("player-table-row");

    for (Map.Entry<String, ZoneDefinition> entry : zoneDefs.entrySet()) {
      ZoneDefinition zd = entry.getValue();
      if (zd.perPlayer()) {
        String zoneId = zd.id() + "_" + playerId;
        HandView hv = new HandView(seatCardWidth);
        zoneHandViews.put(zoneId, hv);
        zoneOwners.put(zoneId, playerId);
        perPlayerHandViews.put(zoneId, hv);

        Label zoneLabel = new Label(formatZoneName(zd.id()));
        zoneLabel.setStyle(
            "-fx-font-size: 11px; -fx-text-fill: #cfd8dc; -fx-font-weight: bold;");

        VBox zoneCol = new VBox(4, zoneLabel, hv);
        zoneCol.setAlignment(Pos.TOP_CENTER);
        zoneCol.getStyleClass().add("player-zone-box");
        zoneCol.setStyle(
            "-fx-padding: 6 10 6 10;"
                + "-fx-background-color: rgba(255,255,255,0.04);"
                + "-fx-background-radius: 8;"
                + "-fx-border-color: rgba(255,255,255,0.18);"
                + "-fx-border-width: 1;"
                + "-fx-border-radius: 8;");
        row.getChildren().add(zoneCol);
      }
    }

    row.getChildren().addAll(betLabel, resultLabel);
    playerRowContainers.put(playerId, row);
    return row;
  }

  private void refreshPlayerInfo(String playerId, PlayerState ps, GameState gameState) {
    Label info = playerInfoLabels.get(playerId);
    if (info != null) {
      info.setText(formatPlayerInfo(ps, gameState));
    }
  }

  /**
   * Renders fold/check/bet using {@link GameState#seatBettingAction(String)} when present
   * (poker-style step semantics) and falls back to the simple "Bet: $X" form otherwise.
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
      text = uiText.containsKey("action.fold") ? uiText.getString("action.fold") : "Fold";
    } else if (lastAction != null) {
      text = formatSeatAction(lastAction, ps);
    } else if (ps.currentBet() > 0) {
      String prefix = uiText.containsKey("table.betPrefix")
          ? uiText.getString("table.betPrefix") : "Bet:";
      text = prefix + "$" + ps.currentBet();
    } else {
      text = "";
    }
    label.setText(text);
  }

  private String formatSeatAction(GameState.SeatBettingAction lastAction, PlayerState ps) {
    return switch (lastAction.kind()) {
      case "fold" -> uiText.containsKey("action.fold")
          ? uiText.getString("action.fold") : "Fold";
      case "check" -> uiText.containsKey("action.check")
          ? uiText.getString("action.check") : "Check";
      case "bet" -> {
        int amt = lastAction.amount() != null ? lastAction.amount() : ps.currentBet();
        String prefix = uiText.containsKey("table.betPrefix")
            ? uiText.getString("table.betPrefix") : "Bet:";
        yield prefix + "$" + amt;
      }
      default -> "";
    };
  }

  private void refreshDealerButton(String playerId, int dealerButtonIndex, List<String> order) {
    Label btn = dealerButtons.get(playerId);
    if (btn == null) {
      return;
    }
    int seatIdx = order.indexOf(playerId);
    boolean isDealer = dealerButtonIndex >= 0 && !order.isEmpty()
        && seatIdx == (dealerButtonIndex % order.size());
    btn.setVisible(isDealer);
    btn.setManaged(isDealer);
  }

  private void refreshActiveHighlight(String playerId, String activePlayer) {
    Pane row = playerRowContainers.get(playerId);
    if (row != null) {
      boolean isActive = playerId.equals(activePlayer);
      if (isActive) {
        if (!row.getStyleClass().contains("active-player-row")) {
          row.getStyleClass().add("active-player-row");
        }
      } else {
        row.getStyleClass().remove("active-player-row");
      }
    }
    boolean handChromeForPokerRing = seatLayout instanceof PokerRingSeatLayout;
    for (Map.Entry<String, HandView> entry : perPlayerHandViews.entrySet()) {
      if (entry.getKey().endsWith("_" + playerId)) {
        HandView hv = entry.getValue();
        hv.getStyleClass().remove(STYLE_ACTIVE_HAND);
        if (handChromeForPokerRing && playerId.equals(activePlayer)) {
          hv.getStyleClass().add(STYLE_ACTIVE_HAND);
        }
      }
    }
  }

  private void refreshFoldedOpponentHand(String playerId, PlayerState ps) {
    if (ps.isActive() || playerId.equals(viewerPlayerId)) {
      return;
    }
    for (Map.Entry<String, HandView> entry : perPlayerHandViews.entrySet()) {
      if (entry.getKey().endsWith("_" + playerId)) {
        entry.getValue().getChildren().clear();
      }
    }
  }

  private void refreshTurnIndicator(String activePlayer) {
    if (turnIndicatorLabel == null) {
      return;
    }
    if (activePlayer != null && !activePlayer.isEmpty()) {
      boolean isYou = activePlayer.equals(viewerPlayerId);
      String text;
      if (isYou) {
        text = uiText.containsKey("table.turn.yourTurn")
            ? uiText.getString("table.turn.yourTurn") : "Your turn";
      } else {
        text = uiText.containsKey("table.turn.playerTurn")
            ? String.format(uiText.getString("table.turn.playerTurn"), activePlayer)
            : activePlayer + "'s turn...";
      }
      turnIndicatorLabel.setText(text);
      turnIndicatorLabel.setVisible(true);
      turnIndicatorLabel.setManaged(true);
    } else {
      turnIndicatorLabel.setVisible(false);
      turnIndicatorLabel.setManaged(false);
    }
  }

  private void refreshResults(Map<String, String> results) {
    for (Map.Entry<String, Label> entry : playerResultLabels.entrySet()) {
      String playerId = entry.getKey();
      String result = results.get(playerId);
      Label label = entry.getValue();
      if (result != null) {
        label.setText(result);
        label.setVisible(true);
        label.setManaged(true);
        label.getStyleClass().removeAll("result-win", "result-lose", "result-push");
        label.getStyleClass().add(
            "WIN".equals(result) ? "result-win"
                : "LOSE".equals(result) ? "result-lose" : "result-push");
      } else {
        label.setVisible(false);
        label.setManaged(false);
      }
    }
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
    String visibilityMode = resolveVisibilityMode(zoneId, zoneDefs);

    for (CardInstance ci : zone.cards()) {
      Card card = toCard(ci, gameState);
      oogasalad.view.card.CardView cv = new oogasalad.view.card.CardView(card, cardWidth);
      cv.setFaceUp(resolveVisibility(ci, visibilityMode, ownerPlayerId));
      hv.getChildren().add(cv);
    }
  }

  private String resolveVisibilityMode(String zoneId, Map<String, ZoneDefinition> zoneDefs) {
    for (ZoneDefinition zd : zoneDefs.values()) {
      if ((zd.perPlayer() && zoneId.startsWith(zd.id() + "_")) || zd.id().equals(zoneId)) {
        Object raw = zd.visibility() != null ? zd.visibility().get("default") : null;
        return raw == null ? "" : String.valueOf(raw).toLowerCase(Locale.ROOT);
      }
    }
    return "";
  }

  /**
   * Determines whether a card should be shown face-up to the viewer. For ownerOnly zones the
   * viewer always sees their own cards; opponents' cards render by face-up state until showdown.
   */
  private boolean resolveVisibility(CardInstance ci, String visibilityMode, String owner) {
    if (VISIBILITY_FACE_UP.equals(visibilityMode)) {
      return true;
    }
    if (VISIBILITY_FACE_DOWN.equals(visibilityMode)) {
      return false;
    }
    if (VISIBILITY_OWNER_ONLY.equals(visibilityMode)) {
      return viewerPlayerId != null && viewerPlayerId.equals(owner);
    }
    return ci.isFaceUp();
  }

  private Card toCard(CardInstance ci, GameState state) {
    CardTemplate template = state.getCardTemplate(ci.cardTypeId());
    if (template == null) {
      String unknown = uiText.containsKey("common.unknown")
          ? uiText.getString("common.unknown") : "Unknown";
      return new Card(ci.instanceId(), unknown, unknown);
    }
    return new Card(ci.cardTypeId(), template.suit(), template.rank());
  }

  private String formatPlayerInfo(PlayerState ps, GameState gameState) {
    StringBuilder sb = new StringBuilder(ps.playerId());
    if (!ps.isActive()) {
      sb.append(" [")
          .append(uiText.containsKey("action.fold") ? uiText.getString("action.fold") : "Fold")
          .append("]");
    }
    if (ps.score() > 0) {
      String scorePrefix = uiText.containsKey("table.scorePrefix")
          ? uiText.getString("table.scorePrefix") : "Score";
      sb.append("  ").append(scorePrefix).append(": ").append(ps.score());
    }
    if (ps.balance() > 0) {
      String chipsPrefix = uiText.containsKey("table.chipsPrefix")
          ? uiText.getString("table.chipsPrefix") : "Chips:";
      sb.append("  ").append(chipsPrefix).append(" $").append(ps.balance());
    }
    String battleInfo = formatActiveBattleInfo(ps.playerId(), gameState);
    if (!battleInfo.isEmpty()) {
      sb.append("  ").append(battleInfo);
    }
    return sb.toString();
  }

  /**
   * For battle-flavored games, returns a label like "Charmander 32/39 HP [poison]" describing the
   * player's active card. Empty for games without a battle roster or active zone.
   */
  private String formatActiveBattleInfo(String playerId, GameState gameState) {
    BattleRoster roster = gameState.battleRoster();
    if (roster == null || roster.size() == 0) {
      return "";
    }
    String zoneId = "active_" + playerId;
    if (!gameState.hasZone(zoneId) || gameState.zone(zoneId).isEmpty()) {
      return "";
    }
    CardInstance ci = gameState.zone(zoneId).peekTop();
    BattleCardState bcs = roster.get(ci.instanceId());
    if (bcs == null) {
      return "";
    }
    CardTemplate t = gameState.getCardTemplate(ci.cardTypeId());
    String name = t != null && t.name() != null && !t.name().isBlank() ? t.name() : ci.cardTypeId();
    StringBuilder sb = new StringBuilder();
    sb.append(name).append(" ").append(bcs.currentHp()).append("/").append(bcs.maxHp()).append(" HP");
    if (!bcs.statuses().isEmpty()) {
      sb.append(" [");
      boolean first = true;
      for (StatusEffect s : bcs.statuses()) {
        if (!first) sb.append(",");
        sb.append(s.id());
        first = false;
      }
      sb.append("]");
    }
    return sb.toString();
  }

  private String formatZoneName(String zoneId) {
    return zoneId.substring(0, 1).toUpperCase(Locale.ROOT)
        + zoneId.substring(1).replaceAll("([A-Z])", " $1");
  }
}
