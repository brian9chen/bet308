package oogasalad.model.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;

/**
 * Mutable, per-hand record of every action that has occurred. Reset between hands.
 * Game-agnostic — callers log actions as they happen, and AI engines read the log
 * when building prompts.
 *
 * @author Brian Chen
 */
public class HandActionLog {

  private final List<ActionEntry> entries = new ArrayList<>();
  private int nextSequence = 0;

  /**
   * Records an action without a chip amount.
   *
   * @param playerId who acted
   * @param action   action name string (e.g. "fold", "call")
   * @param phase    the game phase string (e.g. "preFlop")
   */
  public void record(String playerId, String action, String phase) {
    Objects.requireNonNull(playerId, "playerId");
    Objects.requireNonNull(action, "action");
    Objects.requireNonNull(phase, "phase");
    entries.add(new ActionEntry(playerId, action, OptionalInt.empty(), phase, nextSequence++));
  }

  /**
   * Records an action with a chip amount (bet, call, raise).
   *
   * @param playerId who acted
   * @param action   action name string
   * @param amount   chip amount involved
   * @param phase    the game phase string
   */
  public void record(String playerId, String action, int amount, String phase) {
    Objects.requireNonNull(playerId, "playerId");
    Objects.requireNonNull(action, "action");
    Objects.requireNonNull(phase, "phase");
    entries.add(
        new ActionEntry(playerId, action, OptionalInt.of(amount), phase, nextSequence++));
  }

  /** @return unmodifiable view of all entries logged so far this hand, in chronological order */
  public List<ActionEntry> entries() {
    return Collections.unmodifiableList(entries);
  }

  public int size() {
    return entries.size();
  }

  public boolean isEmpty() {
    return entries.isEmpty();
  }

  /** Clears all entries. Call this at the start of each new hand. */
  public void clear() {
    entries.clear();
    nextSequence = 0;
  }
}
