package oogasalad.model.uno.config;

import java.util.Collections;
import java.util.List;
import oogasalad.model.uno.action.MatchCardCondition;
import oogasalad.model.uno.action.PropertyPayload;

/**
 * Serializable match rule: require {@code n} successful {@link PropertyPayloadConfig} checks.
 *
 * @param n                 minimum successes when {@code exactly} is false; exact count when true
 * @param exactly           if true, {@link MatchCardCondition#hasMatch} requires count == n
 * @param propertyPayloads  atomic property checks (order preserved)
 */
public record MatchExpressionConfig(int n, Boolean exactly, List<PropertyPayloadConfig> propertyPayloads) {

  public MatchExpressionConfig {
    exactly = exactly != null && exactly;
    propertyPayloads =
        propertyPayloads != null ? List.copyOf(propertyPayloads) : Collections.emptyList();
  }

  public MatchCardCondition toMatchCardCondition() {
    List<PropertyPayload> list = propertyPayloads.stream().map(PropertyPayloadConfig::toPayload).toList();
    return new MatchCardCondition(n, exactly, list);
  }

  /** Alias for readability in authoring docs. */
  public List<PropertyPayloadConfig> payloads() {
    return propertyPayloads;
  }
}
