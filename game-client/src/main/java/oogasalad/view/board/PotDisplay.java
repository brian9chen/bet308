package oogasalad.view.board;

import java.util.Objects;
import java.util.ResourceBundle;
import javafx.scene.layout.VBox;
import oogasalad.model.runtime.GameState;

/**
 * Pot/pool readout strategy injected into {@link AuthoredTableView}. Subclasses control how the
 * accumulated chips and per-round bets are rendered.
 *
 * @author Allen Yao
 * @author Andrew Li
 */
public abstract class PotDisplay extends VBox {

  protected final ResourceBundle uiText;

  protected PotDisplay(ResourceBundle uiText) {
    this.uiText = Objects.requireNonNull(uiText, "uiText");
  }

  /** Refreshes the rendered pot/pool labels from the current {@code gameState}. */
  public abstract void refresh(GameState gameState);
}
