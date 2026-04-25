package oogasalad.view.board.roundend;

/**
 * Table-area round-end banner behavior (win/lose/etc.) without exposing JavaFX node APIs. Callers
 * that only need to sync or dismiss the popup depend on this narrow contract instead of the full
 * overlay implementation.
 *
 * @author Michael Setji
 */
public interface TableRoundEndPopup {

  /** Whether the given engine round-result token should show this popup. */
  boolean supportsResultToken(String engineToken);

  /** Shows the animated outcome for a supported token; no-op for unsupported tokens. */
  void showResult(String result);

  /** True until the player continues or exits and the host calls hide. */
  boolean isAwaitingUserDismiss();

  /** Clears the popup and stops blocking interaction. */
  void hide();
}
