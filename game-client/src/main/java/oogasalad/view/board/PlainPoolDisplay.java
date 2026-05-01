package oogasalad.view.board;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import oogasalad.model.runtime.GameState;

/**
 * Plain pool display: one label per pool ({@code "PoolName: $X"}). Used by the default
 * {@link RowsSeatLayout} for games without a dedicated pot concept (blackjack, war, etc.).
 *
 * @author Allen Yao
 * @author Andrew Li
 */
public final class PlainPoolDisplay extends PotDisplay {

  private static final double POOL_BAR_SPACING = 16;

  private final HBox poolBar = new HBox(POOL_BAR_SPACING);
  private final Map<String, Label> poolLabels = new LinkedHashMap<>();

  public PlainPoolDisplay(GameState gameState, ResourceBundle uiText) {
    super(uiText);
    setAlignment(Pos.TOP_CENTER);
    if (gameState.pools().isEmpty()) {
      return;
    }
    poolBar.setAlignment(Pos.TOP_CENTER);
    poolBar.getStyleClass().add("pool-bar");
    for (Map.Entry<String, Integer> entry : gameState.pools().entrySet()) {
      Label lbl = new Label(formatPoolLabel(entry.getKey(), entry.getValue()));
      lbl.getStyleClass().add("pool-label");
      poolLabels.put(entry.getKey(), lbl);
      poolBar.getChildren().add(lbl);
    }
    getChildren().add(poolBar);
  }

  @Override
  public void refresh(GameState gameState) {
    for (Map.Entry<String, Label> entry : poolLabels.entrySet()) {
      String poolId = entry.getKey();
      if (gameState.hasPool(poolId)) {
        entry.getValue().setText(formatPoolLabel(poolId, gameState.poolValue(poolId)));
      }
    }
  }

  private String formatPoolLabel(String poolId, int value) {
    String display = uiText.containsKey("table." + poolId)
        ? uiText.getString("table." + poolId)
        : poolId.substring(0, 1).toUpperCase(Locale.ROOT) + poolId.substring(1);
    return display + ": $" + value;
  }
}
