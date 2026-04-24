package oogasalad.view.betting;

import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import oogasalad.model.betting.ChipBettingState;

/**
 * View formatting helpers for chip betting UI labels.
 *
 * @author Allen Yao
 */
public final class ChipBettingFormatter {

  private ChipBettingFormatter() {}

  /**
   * Formats the pending-chip breakdown label.
   *
   * @param chipState current chip state
   * @param uiText i18n bundle
   * @return localized pending-chip breakdown text
   */
  public static String formatChipBreakdown(ChipBettingState chipState, ResourceBundle uiText) {
    if (chipState.selectedChipHistory().isEmpty()) {
      return uiText.getString("action.chipBreakdownPrefix") + " -";
    }
    List<String> parts = new ArrayList<>();
    for (int denomination : ChipBettingState.DEFAULT_CHIP_DENOMINATIONS) {
      int count = chipState.getPendingCount(denomination);
      if (count > 0) {
        parts.add(denomination + "x" + count);
      }
    }
    return uiText.getString("action.chipBreakdownPrefix") + " " + String.join("  ", parts);
  }

  /**
   * Formats the tray inventory label.
   *
   * @param chipState current chip state
   * @param uiText i18n bundle
   * @return localized inventory text
   */
  public static String formatInventoryLabel(ChipBettingState chipState, ResourceBundle uiText) {
    List<String> parts = new ArrayList<>();
    for (int denomination : ChipBettingState.DEFAULT_CHIP_DENOMINATIONS) {
      int count = chipState.getAvailableCount(denomination);
      parts.add(denomination + "x" + count);
    }
    return uiText.getString("action.chipsAvailablePrefix") + " " + String.join("  ", parts);
  }

  /**
   * Formats the committed on-felt amount.
   *
   * @param chipState current chip state
   * @return on-felt amount text
   */
  public static String formatFeltAmount(ChipBettingState chipState) {
    return String.valueOf(chipState.feltTotalValue());
  }
}
