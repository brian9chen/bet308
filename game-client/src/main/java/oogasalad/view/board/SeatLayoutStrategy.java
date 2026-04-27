package oogasalad.view.board;

import java.util.LinkedHashMap;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Seat-layout strategy injected into {@link AuthoredTableView}. Implementations decide how shared
 * areas (turn indicator, draw pile, shared zones, pot) and per-player rows are arranged inside the
 * table-view container.
 *
 * <p>Adding a new layout (e.g. spectator-only, two-row team) means dropping in a new
 * implementation and registering it in {@link AuthoredTableView#forLayout}; no changes to
 * {@code AuthoredTableView} itself or the call sites that pick it.
 *
 * @author Allen Yao
 * @author Andrew Li
 */
public interface SeatLayoutStrategy {

  /**
   * Composes the table-view's children into {@code root}. The root is cleared by
   * {@code AuthoredTableView} before this is called.
   *
   * @param root container to populate
   * @param sharedHeader region containing the turn indicator and any pre-zone labels
   * @param sharedZones region containing community/shared zone hand views
   * @param potDisplay region rendering the pot/pool readout
   * @param playerRows per-player row pane keyed by playerId, in turn order
   * @param viewerPlayerId the local viewer's player id (for "self at bottom" layouts)
   */
  void assemble(
      VBox root,
      Region sharedHeader,
      Region sharedZones,
      Region potDisplay,
      LinkedHashMap<String, Pane> playerRows,
      String viewerPlayerId);

  /**
   * @param viewerCardFitWidth the chosen viewer card width
   * @return the card width to use for non-viewer (opponent) hands; defaults to the same width
   *     as the viewer. Override for compact opponent layouts.
   */
  default double opponentCardFitWidth(double viewerCardFitWidth) {
    return viewerCardFitWidth;
  }
}
