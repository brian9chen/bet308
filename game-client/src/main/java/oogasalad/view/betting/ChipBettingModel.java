package oogasalad.view.betting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

/**
 * Chip tray state for authored-game number actions: pending bet, balance-derived inventory, and
 * on-felt display. Persists across dynamic action panel rebuilds within one game session.
 *
 * On-felt chips are tracked in {@link FeltLedger}. When the engine {@code currentBet} drops from
 * positive to zero, the ledger clears so the UI does not show a stale stack after a round resolves.
 *
 * @author andrewli 
 */
public class ChipBettingModel {

  public static final List<Integer> DEFAULT_CHIP_DENOMINATIONS = List.of(100, 50, 10, 1);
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
   * reports that a wager just left the table (committed bet drops from positive to zero), e.g.
   * after cleanup clears the bet. Intended to be called on every game state update (not only when
   * the betting panel is visible) so {@code lastEngineCommittedBet} tracks the engine through the
   * whole round.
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

  public int getChipCurrentBet() {
    return chipCurrentBet;
  }

  public int getAvailableCount(int denomination) {
    return availableChipCounts.getOrDefault(denomination, 0);
  }

  public int getPendingCount(int denomination) {
    return pendingChipCounts.getOrDefault(denomination, 0);
  }

  public int getFeltCount(int denomination) {
    return felt.get(denomination);
  }

  public int remainingInTray(int denomination) {
    return getAvailableCount(denomination) - getPendingCount(denomination);
  }

  public List<Integer> selectedChipHistory() {
    return Collections.unmodifiableList(selectedChipHistory);
  }

  public boolean isPendingSelectionEmpty() {
    return selectedChipHistory.isEmpty();
  }

  public void addPendingChip(int denomination) {
    selectedChipHistory.add(denomination);
    pendingChipCounts.merge(denomination, 1, Integer::sum);
    chipCurrentBet += denomination;
  }

  public void undoLastPending() {
    if (selectedChipHistory.isEmpty()) {
      return;
    }
    int removed = selectedChipHistory.removeLast();
    pendingChipCounts.computeIfPresent(removed, (k, v) -> Math.max(v - 1, 0));
    chipCurrentBet -= removed;
  }

  public void clearPendingChipSelection() {
    selectedChipHistory.clear();
    pendingChipCounts.replaceAll((k, v) -> 0);
    chipCurrentBet = 0;
  }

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

  public boolean canOpenExchange() {
    if (!isPendingSelectionEmpty()) {
      return false;
    }
    return DEFAULT_CHIP_DENOMINATIONS.stream()
        .filter(d -> getAvailableCount(d) > 0)
        .anyMatch(d -> DEFAULT_CHIP_DENOMINATIONS.stream().anyMatch(other -> other < d));
  }

  public void applyExchange(int sourceDenom, int sourceQty, Map<Integer, Integer> targetQtyByDenom) {
    availableChipCounts.merge(sourceDenom, -sourceQty, Integer::sum);
    for (Map.Entry<Integer, Integer> entry : targetQtyByDenom.entrySet()) {
      int qty = entry.getValue();
      if (qty > 0) {
        availableChipCounts.merge(entry.getKey(), qty, Integer::sum);
      }
    }
  }

  public String formatChipBreakdown(ResourceBundle uiText) {
    if (selectedChipHistory.isEmpty()) {
      return uiText.getString("action.chipBreakdownPrefix") + " -";
    }
    List<String> parts = new ArrayList<>();
    for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
      int count = pendingChipCounts.getOrDefault(denomination, 0);
      if (count > 0) {
        parts.add(denomination + "x" + count);
      }
    }
    return uiText.getString("action.chipBreakdownPrefix") + " " + String.join("  ", parts);
  }

  public String formatInventoryLabel(ResourceBundle uiText) {
    List<String> parts = new ArrayList<>();
    for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
      int count = availableChipCounts.getOrDefault(denomination, 0);
      parts.add(denomination + "x" + count);
    }
    return uiText.getString("action.chipsAvailablePrefix") + " " + String.join("  ", parts);
  }

  public String formatFeltAmount() {
    return String.valueOf(felt.totalValue());
  }

  public boolean hasNonZeroFeltTotal() {
    return felt.totalValue() > 0;
  }

  /** Inline CSS for a chip label by denomination (colors match table felt UX). */
  public static String chipStyleForValue(int value) {
    String color = chipColorForValue(value);
    return "-fx-background-color: " + color + "; "
        + "-fx-text-fill: white; "
        + "-fx-font-weight: bold; "
        + "-fx-border-color: rgba(255,255,255,0.45); "
        + "-fx-border-width: 2px; "
        + "-fx-border-radius: 999; "
        + "-fx-background-radius: 999;";
  }

  public static String chipColorForValue(int value) {
    if (value < 5) {
      return "#5c6bc0";
    }
    if (value < 20) {
      return "#26a69a";
    }
    if (value < 100) {
      return "#fb8c00";
    }
    if (value < 500) {
      return "#8e24aa";
    }
    return "#c62828";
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
