package oogasalad.view.board;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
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
 * Generic table view that renders any authored game's zones without assuming a specific game layout.
 * Shared zones appear at the top; per-player zones are grouped by player at the bottom.
 * Supports poker-style features: pool display, active player highlighting, turn indicator,
 * dealer button, and fold indication.
 *
 * @author Michael Lei
 */
public class AuthoredTableView extends VBox implements GameStateRefreshable {

  private static final double VERTICAL_SPACING = 12;
  private static final double PADDING = 20;
  private static final double PLAYER_ROW_SPACING = 12;
  private static final double ZONE_SPACING = 8;
  private static final int DEALER_BUTTON_SIZE = 24;

  private final double cardFitWidth;
  private final String viewerPlayerId;
  private final Map<String, String> zoneOwners = new LinkedHashMap<>();
  private final Map<String, HandView> zoneHandViews = new LinkedHashMap<>();
  private final Map<String, Label> playerInfoLabels = new LinkedHashMap<>();
  private final Map<String, Label> playerResultLabels = new LinkedHashMap<>();
  private final Map<String, Label> playerBetLabels = new LinkedHashMap<>();
  private final Map<String, Label> dealerButtons = new LinkedHashMap<>();
  private final Map<String, Pane> playerRowContainers = new LinkedHashMap<>();
  private final VBox sharedArea = new VBox(ZONE_SPACING);
  private final VBox playerArea = new VBox(PLAYER_ROW_SPACING);
  private final HBox poolBar = new HBox(16);
  private final Map<String, Label> poolLabels = new LinkedHashMap<>();
  private Label drawPileLabel;
  private Label turnIndicatorLabel;
  private final CardMovementSoundTracker cardMovementSounds = new CardMovementSoundTracker();

  /**
   * @param gameState   current game state
   * @param cardFitWidth card render width
   * @param viewerPlayerId the local/active player whose own cards are always visible
   */
  public AuthoredTableView(GameState gameState, double cardFitWidth, String viewerPlayerId) {
    super(VERTICAL_SPACING);
    this.cardFitWidth = cardFitWidth;
    this.viewerPlayerId = viewerPlayerId;
    setPadding(new Insets(PADDING));
    setAlignment(Pos.TOP_CENTER);
    getStyleClass().addAll("table-view", "authored-table-view");

    sharedArea.setAlignment(Pos.TOP_CENTER);
    playerArea.setAlignment(Pos.BOTTOM_CENTER);
    playerArea.getStyleClass().add("player-area");

    Region spacer = new Region();
    VBox.setVgrow(spacer, Priority.ALWAYS);

    buildLayout(gameState);
    getChildren().addAll(sharedArea, spacer, playerArea);
    refresh(gameState);
  }

  /**
   * Refreshes all zone hand views and labels from the current game state.
   */
  public void refresh(GameState gameState) {
    Map<String, ZoneDefinition> zoneDefs = gameState.definition().zones();

    for (Map.Entry<String, HandView> entry : zoneHandViews.entrySet()) {
      String zoneId = entry.getKey();
      HandView hv = entry.getValue();
      if (!gameState.hasZone(zoneId)) {
        continue;
      }
      ZoneState zone = gameState.zone(zoneId);
      hv.getChildren().clear();

      String owner = zoneOwners.get(zoneId);
      boolean ownerOnly = isOwnerOnly(zoneId, zoneDefs);

      for (CardInstance ci : zone.cards()) {
        Card card = toCard(ci, gameState);
        oogasalad.view.card.CardView cv = new oogasalad.view.card.CardView(card, cardFitWidth);
        cv.setFaceUp(resolveVisibility(ci, ownerOnly, owner));
        hv.getChildren().add(cv);
      }
    }

    // Update pool labels
    for (Map.Entry<String, Label> entry : poolLabels.entrySet()) {
      String poolId = entry.getKey();
      if (gameState.hasPool(poolId)) {
        entry.getValue().setText(formatPoolLabel(poolId, gameState.poolValue(poolId)));
      }
    }

    if (drawPileLabel != null && gameState.hasZone("drawPile")) {
      int remaining = gameState.zone("drawPile").size();
      drawPileLabel.setText("Draw Pile: " + remaining + " cards");
    }

    // Update player info, bets, results, active highlights, dealer button
    String activePlayer = gameState.activePlayerId();
    Object dealerIdx = gameState.getVariable("dealerButtonIndex");
    int dealerButtonIndex = dealerIdx instanceof Number n ? n.intValue() : -1;

    for (Map.Entry<String, Label> entry : playerInfoLabels.entrySet()) {
      String playerId = entry.getKey();
      PlayerState ps = gameState.player(playerId);
      entry.getValue().setText(formatPlayerInfo(ps));
    }

    // Update bet labels
    for (Map.Entry<String, Label> entry : playerBetLabels.entrySet()) {
      String playerId = entry.getKey();
      PlayerState ps = gameState.player(playerId);
      int bet = ps.currentBet();
      entry.getValue().setText(bet > 0 ? "Bet: $" + bet : "");
    }

    // Update dealer buttons
    for (Map.Entry<String, Label> entry : dealerButtons.entrySet()) {
      String playerId = entry.getKey();
      int seatIdx = gameState.turnOrder().indexOf(playerId);
      boolean isDealer = dealerButtonIndex >= 0
          && seatIdx == (dealerButtonIndex % gameState.turnOrder().size());
      entry.getValue().setVisible(isDealer);
      entry.getValue().setManaged(isDealer);
    }

    // Update active player highlighting
    for (Map.Entry<String, Pane> entry : playerRowContainers.entrySet()) {
      String playerId = entry.getKey();
      Pane row = entry.getValue();
      boolean isActive = playerId.equals(activePlayer);
      if (isActive) {
        if (!row.getStyleClass().contains("active-player-row")) {
          row.getStyleClass().add("active-player-row");
        }
      } else {
        row.getStyleClass().remove("active-player-row");
      }
    }

    // Update turn indicator
    if (turnIndicatorLabel != null) {
      if (activePlayer != null && !activePlayer.isEmpty()) {
        boolean isYou = activePlayer.equals(viewerPlayerId);
        turnIndicatorLabel.setText(isYou ? "Your turn" : activePlayer + "'s turn...");
        turnIndicatorLabel.setVisible(true);
        turnIndicatorLabel.setManaged(true);
      } else {
        turnIndicatorLabel.setVisible(false);
        turnIndicatorLabel.setManaged(false);
      }
    }

    // Update round results
    Map<String, String> results = gameState.roundResults();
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
            "WIN".equals(result) ? "result-win" : "LOSE".equals(result) ? "result-lose"
                : "result-push");
      } else {
        label.setVisible(false);
        label.setManaged(false);
      }
    }

    cardMovementSounds.onStateRendered(gameState);
  }

  private void buildLayout(GameState gameState) {
    // Turn indicator at top
    turnIndicatorLabel = new Label();
    turnIndicatorLabel.getStyleClass().add("turn-indicator");
    turnIndicatorLabel.setVisible(false);
    turnIndicatorLabel.setManaged(false);
    sharedArea.getChildren().add(turnIndicatorLabel);

    // Pool display
    if (!gameState.pools().isEmpty()) {
      poolBar.setAlignment(Pos.TOP_CENTER);
      poolBar.getStyleClass().add("pool-bar");
      for (Map.Entry<String, Integer> entry : gameState.pools().entrySet()) {
        Label lbl = new Label(formatPoolLabel(entry.getKey(), entry.getValue()));
        lbl.getStyleClass().add("pool-label");
        poolLabels.put(entry.getKey(), lbl);
        poolBar.getChildren().add(lbl);
      }
      sharedArea.getChildren().add(poolBar);
    }

    if (gameState.hasZone("drawPile")) {
      drawPileLabel = new Label("Draw Pile: " + gameState.zone("drawPile").size() + " cards");
      drawPileLabel.getStyleClass().add("dealer-title");
      sharedArea.getChildren().add(drawPileLabel);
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
        sharedArea.getChildren().add(zoneBox);
      }
    }

    for (String playerId : gameState.turnOrder()) {
      playerArea.getChildren().add(buildPlayerRow(playerId, gameState, zoneDefs));
    }
  }

  private HBox buildPlayerRow(
      String playerId, GameState gameState, Map<String, ZoneDefinition> zoneDefs) {
    PlayerState ps = gameState.player(playerId);

    // Dealer button
    Label dealerBtn = new Label("D");
    dealerBtn.getStyleClass().add("dealer-button");
    dealerBtn.setMinSize(DEALER_BUTTON_SIZE, DEALER_BUTTON_SIZE);
    dealerBtn.setMaxSize(DEALER_BUTTON_SIZE, DEALER_BUTTON_SIZE);
    dealerBtn.setAlignment(Pos.CENTER);
    dealerBtn.setVisible(false);
    dealerBtn.setManaged(false);
    dealerButtons.put(playerId, dealerBtn);

    Label info = new Label(formatPlayerInfo(ps));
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
        HandView hv = new HandView(cardFitWidth);
        zoneHandViews.put(zoneId, hv);
        zoneOwners.put(zoneId, playerId);

        Label zoneLabel = new Label(formatZoneName(zd.id()));
        zoneLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #90a4ae;");

        VBox zoneCol = new VBox(2, zoneLabel, hv);
        zoneCol.setAlignment(Pos.CENTER_LEFT);
        row.getChildren().add(zoneCol);
      }
    }

    row.getChildren().addAll(betLabel, resultLabel);
    playerRowContainers.put(playerId, row);
    return row;
  }

  private String formatPoolLabel(String poolId, int value) {
    String display = poolId.substring(0, 1).toUpperCase() + poolId.substring(1);
    return display + ": $" + value;
  }

  private String formatPlayerInfo(PlayerState ps) {
    StringBuilder sb = new StringBuilder(ps.playerId());
    if (!ps.isActive()) {
      sb.append(" [Fold]");
    }
    if (ps.score() > 0) {
      sb.append("  Score: ").append(ps.score());
    }
    if (ps.balance() > 0) {
      sb.append("  Chips: $").append(ps.balance());
    }
    return sb.toString();
  }

  private String formatZoneName(String zoneId) {
    return zoneId.substring(0, 1).toUpperCase()
        + zoneId.substring(1).replaceAll("([A-Z])", " $1");
  }

  private boolean isOwnerOnly(String zoneId, Map<String, ZoneDefinition> zoneDefs) {
    for (ZoneDefinition zd : zoneDefs.values()) {
      if (zd.perPlayer() && zoneId.startsWith(zd.id() + "_")) {
        return "ownerOnly".equals(zd.visibility().get("default"));
      }
    }
    return false;
  }

  /**
   * Determines whether a card should be shown face-up to the viewer.
   * For ownerOnly zones: viewer always sees own cards; others' cards render by state
   * (face-down until showdown flipAll).
   */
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
      return new Card(ci.instanceId(), "Unknown", "Unknown", null);
    }
    Map<String, Object> attrs = new HashMap<>();
    attrs.put("faceUp", ci.isFaceUp());
    attrs.put("instanceId", ci.instanceId());
    return new Card(ci.cardTypeId(), template.suit(), template.rank(), attrs);
  }
}
