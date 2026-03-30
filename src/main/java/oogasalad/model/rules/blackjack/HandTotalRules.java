package oogasalad.model.rules.blackjack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Maps card rank strings to allowed contributions for hand totals. Each rank may list multiple
 * values such as ace as 1 or 11.
 *
 * @author Michael Lei
 */
public interface HandTotalRules {

  /**
   * Nonnegative values this rank may contribute. Non empty for ranks in play. Order is not relied on.
   *
   * @param rank card rank string
   * @return allowed values
   */
  List<Integer> possibleValuesForRank(String rank);

  /**
   * Builds rules from an explicit map. Missing ranks use integer parse of the rank string when
   * possible, otherwise throws IllegalArgumentException.
   *
   * @param rankToValues rank to value lists
   * @return rules instance
   */
  static HandTotalRules fromRankMap(Map<String, List<Integer>> rankToValues) {
    return new MapHandTotalRules(rankToValues);
  }

  /**
   * Mutable builder for JSON or UI authoring.
   *
   * @return new builder
   */
  static Builder builder() {
    return new Builder();
  }

  final class MapHandTotalRules implements HandTotalRules {

    private final Map<String, List<Integer>> rankToValues;

    MapHandTotalRules(Map<String, List<Integer>> rankToValues) {
      this.rankToValues = new HashMap<>();
      for (var e : rankToValues.entrySet()) {
        List<Integer> copy = List.copyOf(e.getValue());
        if (copy.isEmpty()) {
          throw new IllegalArgumentException("empty values for rank: " + e.getKey());
        }
        this.rankToValues.put(e.getKey(), copy);
      }
    }

    @Override
    public List<Integer> possibleValuesForRank(String rank) {
      Objects.requireNonNull(rank, "rank");
      List<Integer> configured = rankToValues.get(rank);
      if (configured != null) {
        return configured;
      }
      return List.of(Integer.parseInt(rank));
    }
  }

  final class Builder {

    private final Map<String, List<Integer>> map = new HashMap<>();

    public Builder put(String rank, List<Integer> values) {
      Objects.requireNonNull(rank, "rank");
      Objects.requireNonNull(values, "values");
      if (values.isEmpty()) {
        throw new IllegalArgumentException("values must be non-empty");
      }
      map.put(rank, new ArrayList<>(values));
      return this;
    }

    public Builder put(String rank, int... values) {
      List<Integer> list = new ArrayList<>(values.length);
      for (int v : values) {
        list.add(v);
      }
      return put(rank, list);
    }

    public HandTotalRules build() {
      return new MapHandTotalRules(map);
    }
  }
}
