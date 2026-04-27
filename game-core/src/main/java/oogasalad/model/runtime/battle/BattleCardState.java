package oogasalad.model.runtime.battle;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Per-card battle sidecar state: HP, statuses, and stat stages. Lives in {@link BattleRoster},
 * keyed by {@code CardInstance#instanceId()}. Kept as a separate type so the generic engine's
 * {@code CardInstance}/{@code PlayerState} types remain untouched.
 *
 * @author Michael Lei
 */
public final class BattleCardState {

  private final String instanceId;
  private final int maxHp;
  private int currentHp;
  private final EnumSet<StatusEffect> statuses = EnumSet.noneOf(StatusEffect.class);
  private final Map<String, Integer> statStages = new HashMap<>();

  /**
   * @param instanceId owning card instance id
   * @param maxHp maximum HP for this card
   */
  public BattleCardState(String instanceId, int maxHp) {
    this.instanceId = Objects.requireNonNull(instanceId, "instanceId");
    if (maxHp <= 0) {
      throw new IllegalArgumentException("maxHp must be positive: " + maxHp);
    }
    this.maxHp = maxHp;
    this.currentHp = maxHp;
  }

  public String instanceId() {
    return instanceId;
  }

  public int maxHp() {
    return maxHp;
  }

  public int currentHp() {
    return currentHp;
  }

  public boolean isFainted() {
    return currentHp <= 0;
  }

  /** Subtracts {@code amount}, clamping at 0. Returns the actual damage dealt. */
  public int damage(int amount) {
    if (amount <= 0 || isFainted()) {
      return 0;
    }
    int dealt = Math.min(amount, currentHp);
    currentHp -= dealt;
    return dealt;
  }

  /** Adds {@code amount}, clamping at {@code maxHp}. Returns the actual amount healed. */
  public int heal(int amount) {
    if (amount <= 0 || isFainted()) {
      return 0;
    }
    int restored = Math.min(amount, maxHp - currentHp);
    currentHp += restored;
    return restored;
  }

  public boolean hasStatus(StatusEffect s) {
    return statuses.contains(s);
  }

  /** Returns true when the status was newly added. */
  public boolean addStatus(StatusEffect s) {
    return statuses.add(Objects.requireNonNull(s, "status"));
  }

  /** Returns true when the status was actually removed. */
  public boolean removeStatus(StatusEffect s) {
    return statuses.remove(s);
  }

  public Set<StatusEffect> statuses() {
    return Collections.unmodifiableSet(statuses);
  }

  public int statStage(String stat) {
    return statStages.getOrDefault(stat, 0);
  }

  /** Adjusts the stat by delta stages, clamped to [-6, 6] like the canonical battler. */
  public void adjustStatStage(String stat, int delta) {
    int next = Math.max(-6, Math.min(6, statStage(stat) + delta));
    statStages.put(stat, next);
  }

  public void clearStatStages() {
    statStages.clear();
  }

  /** Resets HP and statuses (used after a faint or end of battle). */
  public void resetForNewBattle() {
    currentHp = maxHp;
    statuses.clear();
    statStages.clear();
  }

  @Override
  public String toString() {
    return instanceId + "[hp=" + currentHp + "/" + maxHp + ", st=" + statuses + "]";
  }
}
