package oogasalad.view.board;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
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
 */
public class AuthoredTableView extends VBox {

  private static final double VERTICAL_SPACING = 12;
  private static final double PADDING = 20;
  private static final double PLAYER_ROW_SPACING = 12;
  private static final double ZONE_SPACING = 8;

  private final double cardFitWidth;
  private final String viewerPlayerId;
  private final Map<String, String> zoneOwners = new LinkedHashMap<>();
  private final Map<String, HandView> zoneHandViews = new LinkedHashMap<>();
  private final Map<String, Label> playerInfoLabels = new LinkedHashMap<>();
  private final Map<String, Label> playerResultLabels = new LinkedHashMap<>();
  private final VBox sharedArea = new VBox(ZONE_SPACING);
  private final VBox playerArea = new VBox(PLAYER_ROW_SPACING);
  private Label drawPileLabel;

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

    if (drawPileLabel != null && gameState.hasZone("drawPile")) {
      int remaining = gameState.zone("drawPile").size();
      drawPileLabel.setText("Draw Pile: " + remaining + " cards");
    }

    for (Map.Entry<String, Label> entry : playerInfoLabels.entrySet()) {
      String playerId = entry.getKey();
      PlayerState ps = gameState.player(playerId);
      entry.getValue().setText(formatPlayerInfo(ps));
    }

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
  }

  private void buildLayout(GameState gameState) {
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
    Label info = new Label(formatPlayerInfo(ps));
    info.getStyleClass().add("player-table-info");
    playerInfoLabels.put(playerId, info);

    Label resultLabel = new Label();
    resultLabel.getStyleClass().add("round-result-label");
    resultLabel.setVisible(false);
    resultLabel.setManaged(false);
    playerResultLabels.put(playerId, resultLabel);

    HBox row = new HBox(ZONE_SPACING, info);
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

    row.getChildren().add(resultLabel);
    return row;
  }

  private String formatPlayerInfo(PlayerState ps) {
    StringBuilder sb = new StringBuilder(ps.playerId());
    if (ps.score() > 0) {
      sb.append("  Score: ").append(ps.score());
    }
    if (ps.balance() > 0) {
      sb.append("  Chips: ").append(ps.balance());
    }
    if (ps.currentBet() > 0) {
      sb.append("  Bet: ").append(ps.currentBet());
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
