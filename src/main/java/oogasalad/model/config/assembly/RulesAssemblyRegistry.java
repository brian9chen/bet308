package oogasalad.model.config.assembly;

import java.util.Map;
import oogasalad.model.config.FlowComponents;

/**
 * Registry mapping config flow-component IDs to assembly definitions.
 *
 * @author Allen Yao
 */
public final class RulesAssemblyRegistry {

  public static final String DEALER_COMPARISON_FLOW = FlowComponents.BLACKJACK_TURN_FLOW;
  public static final String STREET_BETTING_FLOW = FlowComponents.POKER_STREET_FLOW;
  public static final String EMPTY_HAND_RACE_FLOW = FlowComponents.UNO_TURN_FLOW;

  private static final Map<String, RulesAssemblyDefinition> DEFINITIONS = Map.of(
      DEALER_COMPARISON_FLOW, new DealerComparisonRulesDefinition(),
      STREET_BETTING_FLOW, new StreetBettingRulesDefinition(),
      EMPTY_HAND_RACE_FLOW, new EmptyHandRaceRulesDefinition());

  private RulesAssemblyRegistry() {}

  public static RulesAssemblyDefinition get(String flowComponent) {
    RulesAssemblyDefinition definition = DEFINITIONS.get(flowComponent);
    if (definition == null) {
      throw new IllegalArgumentException("Unknown flow component: " + flowComponent);
    }
    return definition;
  }
}
