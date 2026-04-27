package oogasalad.view.play;

import java.util.function.Supplier;
import java.util.logging.Logger;
import javafx.scene.Scene;
import javafx.scene.input.KeyEvent;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.runtime.PlayerState;
import oogasalad.net.RemoteGameplaySession;

/**
 * Gameplay cheat keys for testing and demo purposes. All cheats require Shift held down and only
 * affect local (non-network) sessions.
 *
 * <ul>
 *   <li><b>Shift+C</b> — add 500 chips</li>
 *   <li><b>Shift+X</b> — remove 500 chips (clamped to 0)</li>
 *   <li><b>Shift+R</b> — reset balance to 10,000</li>
 *   <li><b>Shift+D</b> — double current balance</li>
 *   <li><b>Shift+B</b> — go broke (set balance to 0)</li>
 * </ul>
 *
 * @author Brian Chen
 */
final class CheatKeyHandler {

  private static final Logger LOG = Logger.getLogger(CheatKeyHandler.class.getName());
  private static final int CHIP_DELTA = 500;
  private static final int RESET_BALANCE = 10_000;

  private final GameplaySession session;
  private final Supplier<String> seatIdSupplier;
  private final Runnable refreshUi;

  CheatKeyHandler(GameplaySession session, Supplier<String> seatIdSupplier, Runnable refreshUi) {
    this.session = session;
    this.seatIdSupplier = seatIdSupplier;
    this.refreshUi = refreshUi;
  }

  void install(Scene scene) {
    scene.addEventFilter(KeyEvent.KEY_PRESSED, this::handleKey);
  }

  private void handleKey(KeyEvent e) {
    if (!e.isShiftDown() || session instanceof RemoteGameplaySession) {
      return;
    }
    String seatId = seatIdSupplier.get();
    if (seatId == null || !session.hasRenderableState()) {
      return;
    }
    PlayerState ps;
    try {
      ps = session.gameState().player(seatId);
    } catch (RuntimeException ex) {
      return;
    }

    boolean handled = switch (e.getCode()) {
      case C -> {
        ps.addBalance(CHIP_DELTA);
        yield true;
      }
      case X -> {
        ps.setBalance(Math.max(0, ps.balance() - CHIP_DELTA));
        yield true;
      }
      case R -> {
        ps.setBalance(RESET_BALANCE);
        yield true;
      }
      case D -> {
        ps.setBalance(ps.balance() * 2);
        yield true;
      }
      case B -> {
        ps.setBalance(0);
        yield true;
      }
      default -> false;
    };

    if (handled) {
      LOG.info(() -> "Cheat [" + e.getCode() + "]: " + ps.playerId()
          + " balance → " + ps.balance());
      e.consume();
      refreshUi.run();
    }
  }
}
