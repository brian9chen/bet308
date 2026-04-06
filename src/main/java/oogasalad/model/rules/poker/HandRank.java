package oogasalad.model.rules.poker;

import java.util.Arrays;
import java.util.Objects;

/**
 * Comparable ranking of a 5-card poker hand. Hands are compared first by {@link HandCategory},
 * then by tiebreaker values (kicker ranks in descending significance).
 *
 * @param category   the hand classification
 * @param tiebreakers ordered rank values for breaking ties within the same category
 * @author Brian Chen
 */
public record HandRank(HandCategory category, int[] tiebreakers) implements Comparable<HandRank> {

  public HandRank {
    Objects.requireNonNull(category, "category");
    Objects.requireNonNull(tiebreakers, "tiebreakers");
  }

  @Override
  public int compareTo(HandRank other) {
    int catCmp = Integer.compare(this.category.ordinal(), other.category.ordinal());
    if (catCmp != 0) {
      return catCmp;
    }
    int len = Math.min(this.tiebreakers.length, other.tiebreakers.length);
    for (int i = 0; i < len; i++) {
      int cmp = Integer.compare(this.tiebreakers[i], other.tiebreakers[i]);
      if (cmp != 0) {
        return cmp;
      }
    }
    return Integer.compare(this.tiebreakers.length, other.tiebreakers.length);
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof HandRank hr)) return false;
    return category == hr.category && Arrays.equals(tiebreakers, hr.tiebreakers);
  }

  @Override
  public int hashCode() {
    return 31 * category.hashCode() + Arrays.hashCode(tiebreakers);
  }

  @Override
  public String toString() {
    return category + " " + Arrays.toString(tiebreakers);
  }
}
