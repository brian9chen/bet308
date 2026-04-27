package oogasalad.model.authoring.profile;

import java.util.Locale;

/**
 * Declares the seat-layout strategy the table view should use to render an authored game.
 * <p>Carried in {@link oogasalad.model.authoring.GameMeta} so the view layer can pick a layout
 * strategy from the definition itself instead of sniffing filenames or game names.
 *
 * @author Allen Yao
 * @author Andrew Li
 */
public enum TableLayout {
  /** Default: shared zones at top, player rows stacked below in turn order. */
  ROWS("rows"),
  /** Poker-style: opponents wrap above community/pot area, viewer alone at the bottom. */
  POKER_RING("poker_ring"),
  /** Battle-grid: opponent active+bench at top, viewer active+bench at bottom. */
  BATTLE_GRID("battle_grid");

  private final String id;

  TableLayout(String id) {
    this.id = id;
  }

  /** @return the canonical lowercase identifier used in JSON */
  public String id() {
    return id;
  }

  /**
   * @param id case-insensitive id such as "rows" or "poker_ring"
   * @return the matching layout, or {@link #ROWS} when {@code id} is null/blank/unknown
   */
  public static TableLayout fromId(String id) {
    if (id == null || id.isBlank()) {
      return ROWS;
    }
    String normalized = id.trim().toLowerCase(Locale.ROOT);
    for (TableLayout t : values()) {
      if (t.id.equals(normalized)) {
        return t;
      }
    }
    return ROWS;
  }
}
