package oogasalad.model.config;

import java.util.List;
import java.util.ResourceBundle;
import oogasalad.model.rules.ActionType;

/**
 * @author andrewli
 * Static factory methods returning default {@link ActionPanelConfig} instances
 * for each supported game (Blackjack, Poker, Uno).
 *
 */
public class ActionPanelConfigs {

  private static final String DEFAULT_UI_BUNDLE = "i18n.English";
  private static final List<Integer> DEFAULT_CHIP_DENOMINATIONS = List.of(100, 50, 10, 1);

  private ActionPanelConfigs() {} // utility class — not instantiable

  public static ActionPanelConfig forBlackjack() {
    return forBlackjack(ResourceBundle.getBundle(DEFAULT_UI_BUNDLE));
  }

  public static ActionPanelConfig forBlackjack(ResourceBundle uiText) {
    return new ActionPanelConfig(List.of(
        new ActionButtonConfig(ActionType.HIT, localizeActionLabel(uiText, ActionType.HIT), "btn-hit"),
        new ActionButtonConfig(ActionType.STAND, localizeActionLabel(uiText, ActionType.STAND), "btn-stand"),
        new ActionButtonConfig(ActionType.DOUBLE_DOWN,
            localizeActionLabel(uiText, ActionType.DOUBLE_DOWN), "btn-double-down"),
        new ActionButtonConfig(ActionType.NEW_ROUND,
            localizeActionLabel(uiText, ActionType.NEW_ROUND), "btn-new-round")
    ), true, 10, 500, 50, DEFAULT_CHIP_DENOMINATIONS);
  }

  public static ActionPanelConfig forPoker() {
    return forPoker(ResourceBundle.getBundle(DEFAULT_UI_BUNDLE));
  }

  public static ActionPanelConfig forPoker(ResourceBundle uiText) {
    return new ActionPanelConfig(List.of(
        new ActionButtonConfig(ActionType.FOLD, localizeActionLabel(uiText, ActionType.FOLD), "btn-fold"),
        new ActionButtonConfig(ActionType.CALL, localizeActionLabel(uiText, ActionType.CALL), "btn-call"),
        new ActionButtonConfig(ActionType.RAISE, localizeActionLabel(uiText, ActionType.RAISE), "btn-raise"),
        new ActionButtonConfig(ActionType.CHECK, localizeActionLabel(uiText, ActionType.CHECK), "btn-check"),
        new ActionButtonConfig(ActionType.NEW_ROUND,
            localizeActionLabel(uiText, ActionType.NEW_ROUND), "btn-new-round")
    ), false, 0, 0, 0, List.of(), true);
  }

  public static ActionPanelConfig forUno() {
    return forUno(ResourceBundle.getBundle(DEFAULT_UI_BUNDLE));
  }

  public static ActionPanelConfig forUno(ResourceBundle uiText) {
    return new ActionPanelConfig(List.of(
        new ActionButtonConfig(ActionType.DRAW_CARD,
            localizeActionLabel(uiText, ActionType.DRAW_CARD), "btn-draw"),
        new ActionButtonConfig(ActionType.CALL_UNO,
            localizeActionLabel(uiText, ActionType.CALL_UNO), "btn-uno"),
        new ActionButtonConfig(ActionType.NEW_ROUND,
            localizeActionLabel(uiText, ActionType.NEW_ROUND), "btn-new-round")
    ), false, 0, 0, 0, List.of(), false);
  }

  private static String localizeActionLabel(ResourceBundle uiText, ActionType action) {
    return switch (action) {
      case HIT -> uiText.getString("action.hit");
      case STAND -> uiText.getString("action.stand");
      case DOUBLE_DOWN -> uiText.getString("action.doubleDown");
      case FOLD -> uiText.getString("action.fold");
      case CALL -> uiText.getString("action.call");
      case RAISE -> uiText.getString("action.raise");
      case CHECK -> uiText.getString("action.check");
      case DRAW_CARD -> uiText.getString("action.draw");
      case CALL_UNO -> uiText.getString("action.uno");
      case NEW_ROUND -> uiText.getString("action.newRound");
      default -> action.name();
    };
  }
}
