package oogasalad.model.rules.poker;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.data.Card;

/**
 * Evaluates 5-card poker hands and finds the best hand from 7 cards (2 hole + 5 community).
 * Uses {@link Card#getRank()} string values from the standard 52-card deck.
 *
 * @author Brian Chen
 */
public final class PokerHandEvaluator {

  private static final int HAND_SIZE = 5;
  private static final int ACE_HIGH = 14;
  private static final int ROYAL_FLUSH_LOW = 10;

  private static final Map<String, Integer> RANK_VALUES = buildRankValues();

  private PokerHandEvaluator() {}

  /**
   * Finds the best 5-card hand from the player's hole cards and community cards combined.
   *
   * @param holeCards      player's 2 hole cards
   * @param communityCards 3-5 community cards on the board
   * @return the best achievable hand rank
   */
  public static HandRank bestHand(List<Card> holeCards, List<Card> communityCards) {
    Objects.requireNonNull(holeCards, "holeCards");
    Objects.requireNonNull(communityCards, "communityCards");
    List<Card> allCards = new ArrayList<>(holeCards.size() + communityCards.size());
    allCards.addAll(holeCards);
    allCards.addAll(communityCards);

    if (allCards.size() < HAND_SIZE) {
      throw new IllegalArgumentException("Need at least 5 cards, got " + allCards.size());
    }

    HandRank best = null;
    List<int[]> combos = combinations(allCards.size(), HAND_SIZE);
    for (int[] combo : combos) {
      List<Card> hand = new ArrayList<>(HAND_SIZE);
      for (int idx : combo) {
        hand.add(allCards.get(idx));
      }
      HandRank rank = evaluate(hand);
      if (best == null || rank.compareTo(best) > 0) {
        best = rank;
      }
    }
    return best;
  }

  /**
   * Evaluates a single 5-card hand.
   *
   * @param cards exactly 5 cards
   * @return hand rank
   */
  public static HandRank evaluate(List<Card> cards) {
    if (cards.size() != HAND_SIZE) {
      throw new IllegalArgumentException("Expected 5 cards, got " + cards.size());
    }
    int[] ranks = extractSortedRanks(cards);
    boolean flush = isFlush(cards);
    boolean straight = isStraight(ranks);

    if (flush && straight) {
      int highCard = straightHighCard(ranks);
      if (highCard == ACE_HIGH && ranks[0] == ROYAL_FLUSH_LOW) {
        return new HandRank(HandCategory.ROYAL_FLUSH, new int[]{ACE_HIGH});
      }
      return new HandRank(HandCategory.STRAIGHT_FLUSH, new int[]{highCard});
    }

    Map<Integer, Integer> freqMap = frequencyMap(ranks);
    List<GroupInfo> groups = buildGroups(freqMap);

    if (groups.get(0).count == 4) {
      return new HandRank(HandCategory.FOUR_OF_A_KIND,
          new int[]{groups.get(0).rank, groups.get(1).rank});
    }
    if (groups.get(0).count == 3 && groups.get(1).count == 2) {
      return new HandRank(HandCategory.FULL_HOUSE,
          new int[]{groups.get(0).rank, groups.get(1).rank});
    }
    if (flush) {
      return new HandRank(HandCategory.FLUSH, descendingRanks(ranks));
    }
    if (straight) {
      return new HandRank(HandCategory.STRAIGHT, new int[]{straightHighCard(ranks)});
    }
    if (groups.get(0).count == 3) {
      return new HandRank(HandCategory.THREE_OF_A_KIND,
          new int[]{groups.get(0).rank, groups.get(1).rank, groups.get(2).rank});
    }
    if (groups.get(0).count == 2 && groups.get(1).count == 2) {
      int highPair = Math.max(groups.get(0).rank, groups.get(1).rank);
      int lowPair = Math.min(groups.get(0).rank, groups.get(1).rank);
      return new HandRank(HandCategory.TWO_PAIR,
          new int[]{highPair, lowPair, groups.get(2).rank});
    }
    if (groups.get(0).count == 2) {
      int[] kickers = new int[groups.size() - 1];
      for (int i = 1; i < groups.size(); i++) {
        kickers[i - 1] = groups.get(i).rank;
      }
      Arrays.sort(kickers);
      reverse(kickers);
      int[] tb = new int[1 + kickers.length];
      tb[0] = groups.get(0).rank;
      System.arraycopy(kickers, 0, tb, 1, kickers.length);
      return new HandRank(HandCategory.ONE_PAIR, tb);
    }
    return new HandRank(HandCategory.HIGH_CARD, descendingRanks(ranks));
  }

  static int rankValue(Card card) {
    return RANK_VALUES.getOrDefault(card.getRank(), 0);
  }

  // --- internals ---

  private static int[] extractSortedRanks(List<Card> cards) {
    int[] ranks = new int[cards.size()];
    for (int i = 0; i < cards.size(); i++) {
      ranks[i] = rankValue(cards.get(i));
    }
    Arrays.sort(ranks);
    return ranks;
  }

  private static boolean isFlush(List<Card> cards) {
    String suit = cards.get(0).getSuit();
    for (int i = 1; i < cards.size(); i++) {
      if (!cards.get(i).getSuit().equals(suit)) {
        return false;
      }
    }
    return true;
  }

  private static boolean isStraight(int[] sortedRanks) {
    // Ace-low straight: A-2-3-4-5
    if (sortedRanks[4] == ACE_HIGH
        && sortedRanks[0] == 2 && sortedRanks[1] == 3
        && sortedRanks[2] == 4 && sortedRanks[3] == 5) {
      return true;
    }
    for (int i = 1; i < sortedRanks.length; i++) {
      if (sortedRanks[i] != sortedRanks[i - 1] + 1) {
        return false;
      }
    }
    return true;
  }

  private static int straightHighCard(int[] sortedRanks) {
    // Ace-low straight: high card is 5
    if (sortedRanks[4] == ACE_HIGH && sortedRanks[0] == 2) {
      return 5;
    }
    return sortedRanks[sortedRanks.length - 1];
  }

  private static Map<Integer, Integer> frequencyMap(int[] ranks) {
    Map<Integer, Integer> freq = new HashMap<>();
    for (int r : ranks) {
      freq.merge(r, 1, Integer::sum);
    }
    return freq;
  }

  private record GroupInfo(int rank, int count) {}

  private static List<GroupInfo> buildGroups(Map<Integer, Integer> freqMap) {
    List<GroupInfo> groups = new ArrayList<>();
    for (var entry : freqMap.entrySet()) {
      groups.add(new GroupInfo(entry.getKey(), entry.getValue()));
    }
    groups.sort((a, b) -> {
      int cmp = Integer.compare(b.count, a.count);
      return cmp != 0 ? cmp : Integer.compare(b.rank, a.rank);
    });
    return groups;
  }

  private static int[] descendingRanks(int[] sortedAsc) {
    int[] desc = Arrays.copyOf(sortedAsc, sortedAsc.length);
    reverse(desc);
    return desc;
  }

  private static void reverse(int[] arr) {
    for (int l = 0, r = arr.length - 1; l < r; l++, r--) {
      int tmp = arr[l];
      arr[l] = arr[r];
      arr[r] = tmp;
    }
  }

  private static List<int[]> combinations(int n, int k) {
    List<int[]> result = new ArrayList<>();
    combHelper(result, new int[k], 0, 0, n, k);
    return result;
  }

  private static void combHelper(List<int[]> result, int[] current, int start, int idx, int n, int k) {
    if (idx == k) {
      result.add(Arrays.copyOf(current, current.length));
      return;
    }
    for (int i = start; i < n; i++) {
      current[idx] = i;
      combHelper(result, current, i + 1, idx + 1, n, k);
    }
  }

  private static Map<String, Integer> buildRankValues() {
    Map<String, Integer> m = new HashMap<>();
    m.put("2", 2);
    m.put("3", 3);
    m.put("4", 4);
    m.put("5", 5);
    m.put("6", 6);
    m.put("7", 7);
    m.put("8", 8);
    m.put("9", 9);
    m.put("10", 10);
    m.put("Jack", 11);
    m.put("Queen", 12);
    m.put("King", 13);
    m.put("Ace", 14);
    return Collections.unmodifiableMap(m);
  }
}
