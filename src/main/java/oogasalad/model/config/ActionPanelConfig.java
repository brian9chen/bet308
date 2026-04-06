package oogasalad.model.config;

import java.util.List;

/**
 * @author andrewli
 * A data record. Represents a the full panel spec for a game.
 * */
public record ActionPanelConfig(
    List<ActionButtonConfig> buttons,
    boolean showBetControls,
    int minBet,
    int maxBet,
    int defaultBet,
    List<Integer> chipDenominations,
    boolean useSimpleBetting
) {

  public ActionPanelConfig(
      List<ActionButtonConfig> buttons,
      boolean showBetControls,
      int minBet,
      int maxBet,
      int defaultBet,
      List<Integer> chipDenominations) {
    this(buttons, showBetControls, minBet, maxBet, defaultBet, chipDenominations, false);
  }
}
