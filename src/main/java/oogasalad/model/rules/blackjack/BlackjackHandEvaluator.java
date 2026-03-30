package oogasalad.model.rules.blackjack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import oogasalad.model.data.Card;
import oogasalad.model.data.Hand;

/**
 * Computes blackjack hand totals from HandTotalRules. Natural size comes from constructor args.
 *
 * @author Michael Lei
 */
public final class BlackjackHandEvaluator {

  private final int bustThreshold;
  private final HandTotalRules handTotalRules;
  private final int naturalHandCardCount;

  /**
   * @param bustThreshold maximum non bust total
   * @param handTotalRules rank value rules
   * @param naturalHandCardCount card count for a natural
   */
  public BlackjackHandEvaluator(
      int bustThreshold, HandTotalRules handTotalRules, int naturalHandCardCount) {
    if (bustThreshold < 1) {
      throw new IllegalArgumentException("bustThreshold");
    }
    if (naturalHandCardCount < 1) {
      throw new IllegalArgumentException("naturalHandCardCount");
    }
    this.bustThreshold = bustThreshold;
    this.handTotalRules = Objects.requireNonNull(handTotalRules, "handTotalRules");
    this.naturalHandCardCount = naturalHandCardCount;
  }

  public int bustThreshold() {
    return bustThreshold;
  }

  public int naturalHandCardCount() {
    return naturalHandCardCount;
  }

  public HandTotalRules handTotalRules() {
    return handTotalRules;
  }

  /**
   * Best total: highest sum at or under bust threshold if possible, else smallest bust over threshold.
   *
   * @param hand hand to score
   * @return best total
   */
  public int bestTotal(Hand hand) {
    Set<Integer> sums = possibleSums(hand);
    if (sums.isEmpty()) {
      return 0;
    }
    int bestUnder = Integer.MIN_VALUE;
    int minOver = Integer.MAX_VALUE;
    for (int s : sums) {
      if (s <= bustThreshold) {
        bestUnder = Math.max(bestUnder, s);
      } else {
        minOver = Math.min(minOver, s);
      }
    }
    if (bestUnder != Integer.MIN_VALUE) {
      return bestUnder;
    }
    return minOver;
  }

  /**
   * True when the best total can use a non minimum value for at least one rank.
   *
   * @param hand hand to inspect
   * @return true if soft
   */
  public boolean isSoft(Hand hand) {
    int target = bestTotal(hand);
    List<Card> cards = new ArrayList<>();
    for (Card c : hand) {
      cards.add(c);
    }
    return canSumWithNonMinimum(cards, 0, target, false);
  }

  /**
   * @param hand hand to test
   * @return true if total is over bust threshold
   */
  public boolean isBust(Hand hand) {
    return bestTotal(hand) > bustThreshold;
  }

  /**
   * Natural when card count matches naturalHandCardCount and best total equals bust threshold.
   *
   * @param hand hand to test
   * @return true if natural blackjack
   */
  public boolean isNaturalBlackjack(Hand hand) {
    return hand.size() == naturalHandCardCount && bestTotal(hand) == bustThreshold;
  }

  private Set<Integer> possibleSums(Hand hand) {
    Set<Integer> sums = new HashSet<>();
    sums.add(0);
    for (Card c : hand) {
      List<Integer> opts = handTotalRules.possibleValuesForRank(c.getRank());
      if (opts.isEmpty()) {
        throw new IllegalStateException("no values for rank: " + c.getRank());
      }
      Set<Integer> next = new HashSet<>();
      for (int s : sums) {
        for (int v : opts) {
          next.add(s + v);
        }
      }
      sums = next;
    }
    return sums;
  }

  private boolean canSumWithNonMinimum(
      List<Card> cards, int index, int remaining, boolean usedNonMinimum) {
    if (index == cards.size()) {
      return remaining == 0 && usedNonMinimum;
    }
    String rank = cards.get(index).getRank();
    List<Integer> opts = handTotalRules.possibleValuesForRank(rank);
    int minV = Collections.min(opts);
    for (int v : opts) {
      if (v <= remaining
          && canSumWithNonMinimum(
              cards, index + 1, remaining - v, usedNonMinimum || v > minV)) {
        return true;
      }
    }
    return false;
  }
}
