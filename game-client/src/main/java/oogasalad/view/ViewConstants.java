package oogasalad.view;

/**
 * Shared layout measurements for table and authoring views so card sizing stays consistent.
 *
 * @author Brian Chen
 */
public final class ViewConstants {

  /** Default width in pixels for a face-up playing card in the app chrome. */
  public static final double CARD_WIDTH = 72;
  /** Standard height derived from width (tall card ratio). */
  public static final double CARD_ASPECT_RATIO = 1.4;

  private ViewConstants() {
  }
}
