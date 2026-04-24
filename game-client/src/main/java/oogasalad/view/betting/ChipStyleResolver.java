package oogasalad.view.betting;

/**
 * View styling helpers for chip rendering.
 *
 * @author Allen Yao
 */
public final class ChipStyleResolver {

  private ChipStyleResolver() {}

  /**
   * Returns the CSS class name for a chip denomination tier.
   *
   * @param value chip denomination
   * @return CSS style class to apply
   */
  public static String chipToneClassForValue(int value) {
    if (value < 5) {
      return "chip-tone-low";
    }
    if (value < 20) {
      return "chip-tone-mid";
    }
    if (value < 100) {
      return "chip-tone-high";
    }
    if (value < 500) {
      return "chip-tone-premium";
    }
    return "chip-tone-jackpot";
  }
}
