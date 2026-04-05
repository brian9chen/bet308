package oogasalad.model.uno.config;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import oogasalad.model.uno.action.MatchCardUnitCondition;
import oogasalad.model.uno.action.Operator;

/**
 * Nested boolean structure for when a card may be played on the discard pile.
 *
 * @param nestedConditions operator to list of atomic conditions
 */
public record MatchCardCondition(Map<Operator, List<MatchCardUnitCondition>> nestedConditions) {

  public MatchCardCondition {
    nestedConditions =
        nestedConditions != null
            ? nestedConditions.entrySet().stream()
                .collect(
                    java.util.stream.Collectors.toUnmodifiableMap(
                        Map.Entry::getKey,
                        e -> List.copyOf(e.getValue())))
            : Collections.emptyMap();
  }
}
