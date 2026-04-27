package oogasalad.model.betting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import oogasalad.model.constants.GameDefaults;

/**
 * Pure chip tray state for authored-game number actions: pending bet, balance-derived inventory,
 * and on-felt display.
 *
 * @author Allen Yao
 * @author Andrew Li
 */
public class ChipBettingState {

  /** Default denominations used by the authored-game chip tray. */
  public static final List<Integer> DEFAULT_CHIP_DENOMINATIONS =
      GameDefaults.DEFAULT_CHIP_DENOMINATIONS;
  /** Maximum number of chip tokens rendered in compact tray/felt previews. */
  public static final int MAX_VISIBLE_CHIPS = 18;

  private final List<Integer> selectedChipHistory = new ArrayList<>();
  private final Map<Integer, Integer> pendingChipCounts = new LinkedHashMap<>();
  private final Map<Integer, Integer> availableChipCounts = new LinkedHashMap<>();
  private final FeltLedger felt = new FeltLedger();
  private int chipCurrentBet;
  private boolean chipInventoryInitialized;

  /** Last {@code currentBet} from the engine; used to detect round resolution (bet drops to zero). */
  private int lastEngineCommittedBet;

  /** Resets all chip state for a new game. */
  public void reset() {
    selectedChipHistory.clear();
    pendingChipCounts.clear();
    availableChipCounts.clear();
    felt.reset();
    chipCurrentBet = 0;
    chipInventoryInitialized = false;
    lastEngineCommittedBet = 0;
    for (int d : DEFAULT_CHIP_DENOMINATIONS) {
      pendingChipCounts.put(d, 0);
      availableChipCounts.put(d, 0);
    }
  }

  /**
   * Syncs available chips from the player's cash balance, and clears on-felt chips when the engine
   * reports that a wager just left the table.
   */
  public void updateChipState(int playerBalance, int engineCommittedBet) {
    if (engineCommittedBet == 0 && lastEngineCommittedBet > 0) {
      felt.clear();
    }
    lastEngineCommittedBet = engineCommittedBet;

    int normalizedBalance = Math.max(playerBalance, 0);
    boolean balanceChanged = !chipInventoryInitialized || normalizedBalance != currentChipBalance();

    if (balanceChanged) {
      Map<Integer, Integer> nextAvailable = decomposeStackAmount(normalizedBalance);
      for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
        availableChipCounts.put(denomination, nextAvailable.getOrDefault(denomination, 0));
      }
      if (chipInventoryInitialized && !selectionFitsInventory()) {
        clearPendingChipSelection();
      }
    }
    chipInventoryInitialized = true;
  }

  /** @return current pending bet total assembled from selected chips */
  public int getChipCurrentBet() {
    return chipCurrentBet;
  }

  /**
   * @param denomination chip denomination value
   * @return available count for this denomination in the tray
   */
  public int getAvailableCount(int denomination) {
    return availableChipCounts.getOrDefault(denomination, 0);
  }

  /**
   * @param denomination chip denomination value
   * @return pending (currently selected) count for this denomination
   */
  public int getPendingCount(int denomination) {
    return pendingChipCounts.getOrDefault(denomination, 0);
  }

  /**
   * @param denomination chip denomination value
   * @return committed on-felt count for this denomination
   */
  public int getFeltCount(int denomination) {
    return felt.get(denomination);
  }

  /**
   * @param denomination chip denomination value
   * @return remaining chips that can still be selected in the tray
   */
  public int remainingInTray(int denomination) {
    return getAvailableCount(denomination) - getPendingCount(denomination);
  }

  /** @return immutable history of selected chip denominations */
  public List<Integer> selectedChipHistory() {
    return Collections.unmodifiableList(selectedChipHistory);
  }

  /** @return true when there is no pending chip selection */
  public boolean isPendingSelectionEmpty() {
    return selectedChipHistory.isEmpty();
  }

  /**
   * Adds one chip to the pending selection.
   *
   * @param denomination chip denomination value
   */
  public void addPendingChip(int denomination) {
    selectedChipHistory.add(denomination);
    pendingChipCounts.merge(denomination, 1, Integer::sum);
    chipCurrentBet += denomination;
  }

  /** Removes the most recently selected pending chip, if present. */
  public void undoLastPending() {
    if (selectedChipHistory.isEmpty()) {
      return;
    }
    int removed = selectedChipHistory.removeLast();
    pendingChipCounts.computeIfPresent(removed, (k, v) -> Math.max(v - 1, 0));
    chipCurrentBet -= removed;
  }

  /**
   * Removes one pending chip at the given index in the selection order (0 = first placed, size-1 =
   * most recent). No-op if the index is out of range.
   *
   * @param index index into {@link #selectedChipHistory()}
   */
  public void removePendingAt(int index) {
    if (index < 0 || index >= selectedChipHistory.size()) {
      return;
    }
    int removed = selectedChipHistory.remove(index);
    pendingChipCounts.computeIfPresent(removed, (k, v) -> Math.max(v - 1, 0));
    chipCurrentBet -= removed;
  }

  /** Clears all pending chips and resets pending bet to zero. */
  public void clearPendingChipSelection() {
    selectedChipHistory.clear();
    pendingChipCounts.replaceAll((k, v) -> 0);
    chipCurrentBet = 0;
  }

  /**
   * @param denomination chip denomination value
   * @return true when at least one chip of this denomination is selectable
   */
  public boolean hasAvailableChip(int denomination) {
    return remainingInTray(denomination) > 0;
  }

  /**
   * Copies the current pending stack onto the felt, then clears the pending selection.
   *
   * @return the bet total that was pending
   */
  public int commitPendingToFeltAndClear() {
    felt.copyFromPending(pendingChipCounts);
    int betAmount = chipCurrentBet;
    clearPendingChipSelection();
    return betAmount;
  }

  /**
   * @return true when exchange dialog can be opened for the current tray state
   */
  public boolean canOpenExchange() {
    if (!isPendingSelectionEmpty()) {
      return false;
    }
    return DEFAULT_CHIP_DENOMINATIONS.stream()
        .filter(d -> getAvailableCount(d) > 0)
        .anyMatch(d -> DEFAULT_CHIP_DENOMINATIONS.stream().anyMatch(other -> other < d));
  }

  /**
   * Applies a value-preserving chip exchange to the available tray inventory.
   *
   * @param sourceDenom source denomination consumed
   * @param sourceQty quantity of source chips consumed
   * @param targetQtyByDenom replacement counts by target denomination
   */
  public void applyExchange(int sourceDenom, int sourceQty, Map<Integer, Integer> targetQtyByDenom) {
    availableChipCounts.merge(sourceDenom, -sourceQty, Integer::sum);
    for (Map.Entry<Integer, Integer> entry : targetQtyByDenom.entrySet()) {
      int qty = entry.getValue();
      if (qty > 0) {
        availableChipCounts.merge(entry.getKey(), qty, Integer::sum);
      }
    }
  }

  /** @return total value of chips currently committed on felt */
  public int feltTotalValue() {
    return felt.totalValue();
  }

  /** @return true when committed on-felt chip value is non-zero */
  public boolean hasNonZeroFeltTotal() {
    return felt.totalValue() > 0;
  }

  private int currentChipBalance() {
    return availableChipCounts.values().stream()
        .mapToInt(Integer::intValue).sum()
        * DEFAULT_CHIP_DENOMINATIONS.stream().mapToInt(Integer::intValue).sum();
  }

  private boolean selectionFitsInventory() {
    for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
      if (pendingChipCounts.getOrDefault(denomination, 0)
          > availableChipCounts.getOrDefault(denomination, 0)) {
        return false;
      }
    }
    return true;
  }

  private static Map<Integer, Integer> decomposeStackAmount(int amount) {
    Map<Integer, Integer> counts = new LinkedHashMap<>();
    for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
      counts.put(denomination, 0);
    }
    int remaining = Math.max(amount, 0);
    if (remaining == 0) {
      return counts;
    }

    int minimumOneEachCost = DEFAULT_CHIP_DENOMINATIONS.stream().mapToInt(Integer::intValue).sum();
    if (remaining >= minimumOneEachCost) {
      for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
        counts.put(denomination, 1);
        remaining -= denomination;
      }
    }

    for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
      int extra = remaining / denomination;
      counts.put(denomination, counts.get(denomination) + extra);
      remaining -= extra * denomination;
    }
    return counts;
  }

  /**
   * Visual stack of chips already committed on the table for the current betting context. Cleared
   * when the engine has no committed bet or on full model reset.
   */
  private static final class FeltLedger {
    private final Map<Integer, Integer> counts = new LinkedHashMap<>();

    FeltLedger() {
      reset();
    }

    void reset() {
      counts.clear();
      for (int d : DEFAULT_CHIP_DENOMINATIONS) {
        counts.put(d, 0);
      }
    }

    void clear() {
      counts.replaceAll((k, v) -> 0);
    }

    void copyFromPending(Map<Integer, Integer> pending) {
      for (int d : DEFAULT_CHIP_DENOMINATIONS) {
        counts.put(d, pending.getOrDefault(d, 0));
      }
    }

    int get(int denomination) {
      return counts.getOrDefault(denomination, 0);
    }

    int totalValue() {
      int total = 0;
      for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
        total += denomination * counts.getOrDefault(denomination, 0);
      }
      return total;
    }
  }
}
