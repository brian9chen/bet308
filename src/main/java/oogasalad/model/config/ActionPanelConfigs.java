package oogasalad.model.config;

import java.util.List;
import oogasalad.model.rules.ActionType;

/**
 * @author andrewli
 * Static factory methods returning default {@link ActionPanelConfig} instances
 * for each supported game (Blackjack, Poker, Uno).
 *
 */
public class ActionPanelConfigs {

  private ActionPanelConfigs() {} // utility class — not instantiable

  public static ActionPanelConfig forBlackjack() {
    return new ActionPanelConfig(List.of(
        new ActionButtonConfig(ActionType.HIT,         "Hit",         "btn-hit"),
        new ActionButtonConfig(ActionType.STAND,       "Stand",       "btn-stand"),
        new ActionButtonConfig(ActionType.DOUBLE_DOWN, "Double Down", "btn-double-down")
    ), true, 10, 500, 50); // FIXED: defaultBet = 50
  }

  public static ActionPanelConfig forPoker() {
    return new ActionPanelConfig(List.of(
        new ActionButtonConfig(ActionType.FOLD,  "Fold",  "btn-fold"),
        new ActionButtonConfig(ActionType.CALL,  "Call",  "btn-call"),
        new ActionButtonConfig(ActionType.RAISE, "Raise", "btn-raise"),
        new ActionButtonConfig(ActionType.CHECK, "Check", "btn-check")
    ), true, 20, 1000, 100); // FIXED: defaultBet = 100
  }

  public static ActionPanelConfig forUno() {
    return new ActionPanelConfig(List.of(
        new ActionButtonConfig(ActionType.DRAW_CARD, "Draw", "btn-draw"),
        new ActionButtonConfig(ActionType.CALL_UNO,  "UNO!", "btn-uno")
    ), false, 0, 0, 0); // no betting — all zeros are intentional
  }
}