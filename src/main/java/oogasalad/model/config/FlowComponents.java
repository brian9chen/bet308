package oogasalad.model.config;

import java.util.Map;
import java.util.Objects;
import oogasalad.model.config.assembly.DealerComparisonRulesDefinition;
import oogasalad.model.config.assembly.EmptyHandRaceRulesDefinition;
import oogasalad.model.config.assembly.RulesAssemblyDefinition;
import oogasalad.model.config.assembly.StreetBettingRulesDefinition;

/**
 * Registry for flow component ids and assembly definitions.
 */
public final class FlowComponents {

  public static final String BLACKJACK_TURN_FLOW = "blackjack-turn-flow";
  public static final String POKER_STREET_FLOW = "poker-street-flow";
  public static final String UNO_TURN_FLOW = "uno-turn-flow";

  private static final Map<String, RulesAssemblyDefinition> DEFINITIONS = Map.of(
      BLACKJACK_TURN_FLOW, new DealerComparisonRulesDefinition(),
      POKER_STREET_FLOW, new StreetBettingRulesDefinition(),
      UNO_TURN_FLOW, new EmptyHandRaceRulesDefinition());

  private FlowComponents() {}

  public static RulesAssemblyDefinition resolveFlow(String componentId) {
    Objects.requireNonNull(componentId, "componentId");
    RulesAssemblyDefinition definition = DEFINITIONS.get(componentId);
    if (definition == null) {
      throw new IllegalArgumentException("Unknown flow component: " + componentId);
    }
    return definition;
  }
}

