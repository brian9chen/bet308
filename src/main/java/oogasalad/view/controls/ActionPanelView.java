package oogasalad.view.controls;

import java.util.List;
import oogasalad.model.rules.ActionType;
import java.util.function.Consumer;

/**
 * @author andrewli
 * Likely not needed for extension. However, documents
 * ActionPanel contract, and necessary for Mockito testing.
 */
public interface ActionPanelView {
  void updateAvailableActions(List<ActionType> availableActions);
  void showBetControls(boolean visible);
  void resetForNewRound();
  void setOnActionSelected(Consumer<ActionType> handler);
  void setOnBetPlaced(Consumer<Integer> handler);
}
