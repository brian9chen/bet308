package oogasalad.model.runtime;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Random;

/**
 * Mutable ordered collection of card instances in a zone. Index 0 is the bottom of a stack or the
 * first card in a sequence; the last index is the top.
 *
 * @author Michael Lei
 */
public class ZoneState {

  private final String zoneId;
  private final List<CardInstance> cards = new ArrayList<>();

  public ZoneState(String zoneId) {
    this.zoneId = Objects.requireNonNull(zoneId, "zoneId");
  }

  public String zoneId() {
    return zoneId;
  }

  public int size() {
    return cards.size();
  }

  public boolean isEmpty() {
    return cards.isEmpty();
  }

  public List<CardInstance> cards() {
    return Collections.unmodifiableList(cards);
  }

  public CardInstance get(int index) {
    return cards.get(index);
  }

  public void addToTop(CardInstance card) {
    cards.add(Objects.requireNonNull(card, "card"));
  }

  public void addToBottom(CardInstance card) {
    cards.add(0, Objects.requireNonNull(card, "card"));
  }

  public void addAll(Collection<CardInstance> toAdd) {
    cards.addAll(Objects.requireNonNull(toAdd, "toAdd"));
  }

  public CardInstance drawFromTop() {
    if (cards.isEmpty()) {
      throw new NoSuchElementException("Zone " + zoneId + " is empty");
    }
    return cards.removeLast();
  }

  public CardInstance drawFromBottom() {
    if (cards.isEmpty()) {
      throw new NoSuchElementException("Zone " + zoneId + " is empty");
    }
    return cards.removeFirst();
  }

  /**
   * Draws a card at a uniformly random position.
   *
   * @param random entropy source
   * @return the removed card
   */
  public CardInstance drawRandom(Random random) {
    if (cards.isEmpty()) {
      throw new NoSuchElementException("Zone " + zoneId + " is empty");
    }
    int idx = random.nextInt(cards.size());
    return cards.remove(idx);
  }

  public CardInstance peekTop() {
    if (cards.isEmpty()) {
      throw new NoSuchElementException("Zone " + zoneId + " is empty");
    }
    return cards.getLast();
  }

  public boolean remove(CardInstance card) {
    return cards.remove(card);
  }

  public void clear() {
    cards.clear();
  }

  public void shuffle(Random random) {
    Collections.shuffle(cards, Objects.requireNonNull(random, "random"));
  }

  @Override
  public String toString() {
    return zoneId + cards;
  }
}
