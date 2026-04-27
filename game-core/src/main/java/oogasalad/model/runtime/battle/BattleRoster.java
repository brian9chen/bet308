package oogasalad.model.runtime.battle;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Side-table of {@link BattleCardState}s keyed by card instance id. Held by {@code GameState} and
 * mutated by Pokemon-flavored action handlers. Empty for non-battle games — adding a battle entry
 * is opt-in via {@code initBattleCard}.
 *
 * @author Michael Lei
 */
public final class BattleRoster {

  private final Map<String, BattleCardState> byInstance = new LinkedHashMap<>();

  /**
   * Registers (or replaces) battle state for {@code instanceId} with {@code maxHp}.
   *
   * @param instanceId card instance id
   * @param maxHp maximum HP
   * @return the new state
   */
  public BattleCardState register(String instanceId, int maxHp) {
    Objects.requireNonNull(instanceId, "instanceId");
    BattleCardState bcs = new BattleCardState(instanceId, maxHp);
    byInstance.put(instanceId, bcs);
    return bcs;
  }

  /** @return state for {@code instanceId}, or {@code null} when absent */
  public BattleCardState get(String instanceId) {
    return instanceId == null ? null : byInstance.get(instanceId);
  }

  public boolean contains(String instanceId) {
    return instanceId != null && byInstance.containsKey(instanceId);
  }

  public Map<String, BattleCardState> all() {
    return Collections.unmodifiableMap(byInstance);
  }

  public int size() {
    return byInstance.size();
  }

  public void clear() {
    byInstance.clear();
  }
}
