package oogasalad.model.config;

import java.util.Objects;

/**
 * Action-flow component ids and flow compatibility validation.
 */
public final class ActionComponents {

  public static final String BLACKJACK_ACTION_FLOW = "blackjack-action-flow";
  public static final String POKER_STREET_ACTION_FLOW = "poker-street-action-flow";
  public static final String UNO_RACE_ACTION_FLOW = "uno-race-action-flow";

  private ActionComponents() {}

  public static void validateForFlow(String flowComponent, String actionComponent) {
    Objects.requireNonNull(flowComponent, "flowComponent");
    Objects.requireNonNull(actionComponent, "actionComponent");
    boolean compatible = switch (flowComponent) {
      case FlowComponents.BLACKJACK_TURN_FLOW -> BLACKJACK_ACTION_FLOW.equals(actionComponent);
      case FlowComponents.POKER_STREET_FLOW -> POKER_STREET_ACTION_FLOW.equals(actionComponent);
      case FlowComponents.UNO_TURN_FLOW -> UNO_RACE_ACTION_FLOW.equals(actionComponent);
      default -> false;
    };
    if (!compatible) {
      throw new IllegalArgumentException(
          "Action component '%s' is incompatible with flow '%s'"
              .formatted(actionComponent, flowComponent));
    }
  }
}

