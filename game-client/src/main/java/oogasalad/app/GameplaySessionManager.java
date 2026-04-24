package oogasalad.app;

import java.util.OptionalLong;
import java.util.ResourceBundle;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Logger;
import javafx.stage.Stage;
import oogasalad.model.betting.ChipBettingState;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.runtime.PlayerState;
import oogasalad.net.RemoteGameplaySession;
import oogasalad.view.play.GameSessionPresenter;

/**
 * Owns active gameplay-session state and session-scoped game helpers.
 *
 * @author Allen Yao
 */
public class GameplaySessionManager {

  private static final Logger LOG = Logger.getLogger(GameplaySessionManager.class.getName());

  private final ChipBettingState chipBetting = new ChipBettingState();

  /**
   * Single-thread executor for off-FX AI/LLM work. Shared across game sessions so that only one
   * AI decision runs at a time regardless of how many sessions the user has started.
   */
  private final ExecutorService aiExecutor =
      Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "oogasalad-ai-decision");
        t.setDaemon(true);
        return t;
      });

  private GameplaySession activeGameplaySession;
  private String activeGamePlayerId;

  /** Returns the shared chip-betting state for currently running gameplay screens. */
  public ChipBettingState chipBetting() {
    return chipBetting;
  }

  /**
   * Stores the active gameplay session and local player identifier.
   *
   * @param session active gameplay session (local or remote)
   * @param playerId player id/name used for local-player lookups
   */
  public void activateSession(GameplaySession session, String playerId) {
    activeGameplaySession = session;
    activeGamePlayerId = playerId;
  }

  /**
   * Closes any active gameplay session and clears tracked session state.
   */
  public void closeAndClearSession() {
    if (activeGameplaySession != null) {
      activeGameplaySession.closeSession();
    }
    activeGameplaySession = null;
    activeGamePlayerId = null;
  }

  /**
   * Returns the local player's balance, or empty for remote sessions or on error.
   *
   * @return local-player balance when available, otherwise {@link OptionalLong#empty()}
   */
  public OptionalLong snapshotLocalPlayerBalance() {
    if (activeGameplaySession == null || activeGameplaySession instanceof RemoteGameplaySession) {
      return OptionalLong.empty();
    }
    try {
      PlayerState ps = activeGameplaySession.gameState().player(activeGamePlayerId);
      return ps != null ? OptionalLong.of(ps.balance()) : OptionalLong.empty();
    } catch (RuntimeException ex) {
      LOG.fine("Could not snapshot local player balance: " + ex.getMessage());
      return OptionalLong.empty();
    }
  }

  /**
   * Builds a configured presenter for a gameplay session.
   *
   * @param session session whose state drives the view
   * @param playerName local player identifier
   * @param pathHint source/path hint used by the presenter
   * @param uiText localized UI bundle
   * @param primaryStage stage hosting the gameplay scene
   * @param onExit callback invoked when leaving the gameplay session
   * @return presenter bound to the provided gameplay session
   */
  public GameSessionPresenter buildPresenter(
      GameplaySession session,
      String playerName,
      String pathHint,
      ResourceBundle uiText,
      Stage primaryStage,
      Runnable onExit) {
    return new GameSessionPresenter(
        session, playerName, pathHint,
        chipBetting, uiText, primaryStage, aiExecutor, onExit);
  }

  /**
   * Applies the current account chip balance to the local player's runtime state.
   *
   * @param engine authored game engine to update
   * @param playerName local player identifier in the runtime game state
   * @param chipBalance account chip balance from profile/session state
   * @param guest whether current account is guest mode
   */
  public void applyChipBalanceToEngine(
      AuthoredGameEngine engine, String playerName, long chipBalance, boolean guest) {
    if (guest) {
      return;
    }
    PlayerState human = engine.gameState().player(playerName);
    if (human != null) {
      human.setBalance((int) Math.min(Integer.MAX_VALUE, chipBalance));
    }
  }
}
