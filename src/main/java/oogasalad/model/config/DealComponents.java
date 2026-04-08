package oogasalad.model.config;

import java.util.Objects;

/**
 * Deal-policy component ids and flow compatibility validation.
 */
public final class DealComponents {

  public static final String BLACKJACK_DEAL = "blackjack-deal";
  public static final String POKER_STREET_DEAL = "poker-street-deal";
  public static final String UNO_RACE_DEAL = "uno-race-deal";

  private DealComponents() {}

  public static void validateForFlow(String flowComponent, String dealComponent) {
    Objects.requireNonNull(flowComponent, "flowComponent");
    Objects.requireNonNull(dealComponent, "dealComponent");
    boolean compatible = switch (flowComponent) {
      case FlowComponents.BLACKJACK_TURN_FLOW -> BLACKJACK_DEAL.equals(dealComponent);
      case FlowComponents.POKER_STREET_FLOW -> POKER_STREET_DEAL.equals(dealComponent);
      case FlowComponents.UNO_TURN_FLOW -> UNO_RACE_DEAL.equals(dealComponent);
      default -> false;
    };
    if (!compatible) {
      throw new IllegalArgumentException(
          "Deal component '%s' is incompatible with flow '%s'"
              .formatted(dealComponent, flowComponent));
    }
  }
}

