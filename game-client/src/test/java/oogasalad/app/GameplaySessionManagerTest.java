package oogasalad.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.OptionalLong;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import org.junit.jupiter.api.Test;

class GameplaySessionManagerTest {

  @Test
  void chipBetting_exposedAndStable() {
    GameplaySessionManager mgr = new GameplaySessionManager();
    assertNotNull(mgr.chipBetting());
    assertEquals(mgr.chipBetting(), mgr.chipBetting());
  }

  @Test
  void snapshotLocalPlayerBalance_emptyWhenNoSession() {
    GameplaySessionManager mgr = new GameplaySessionManager();
    assertTrue(mgr.snapshotLocalPlayerBalance().isEmpty());
  }

  @Test
  void snapshotLocalPlayerBalance_readsBalanceFromLocalSession() {
    GameplaySessionManager mgr = new GameplaySessionManager();
    GameplaySession session = mock(GameplaySession.class);
    GameState gs = mock(GameState.class);
    when(session.gameState()).thenReturn(gs);
    when(gs.player("p1")).thenReturn(new PlayerState("p1", "Human", "human", 123));
    mgr.activateSession(session, "p1");
    OptionalLong bal = mgr.snapshotLocalPlayerBalance();
    assertTrue(bal.isPresent());
    assertEquals(123L, bal.getAsLong());
  }

  @Test
  void closeAndClearSession_invokesCloseWhenPresent() {
    GameplaySessionManager mgr = new GameplaySessionManager();
    GameplaySession session = mock(GameplaySession.class);
    mgr.activateSession(session, "x");
    mgr.closeAndClearSession();
    verify(session).closeSession();
    assertTrue(mgr.snapshotLocalPlayerBalance().isEmpty());
  }

  @Test
  void applyChipBalanceToEngine_guest_skipsUpdate() {
    GameplaySessionManager mgr = new GameplaySessionManager();
    AuthoredGameEngine engine = mock(AuthoredGameEngine.class);
    mgr.applyChipBalanceToEngine(engine, "You", 9999L, true);
    verify(engine, never()).gameState();
  }

  @Test
  void applyChipBalanceToEngine_nonGuest_updatesHumanBalance() {
    GameplaySessionManager mgr = new GameplaySessionManager();
    AuthoredGameEngine engine = mock(AuthoredGameEngine.class);
    GameState gs = mock(GameState.class);
    PlayerState human = new PlayerState("You", "Human", "human", 10);
    when(engine.gameState()).thenReturn(gs);
    when(gs.player("You")).thenReturn(human);
    mgr.applyChipBalanceToEngine(engine, "You", 500L, false);
    assertEquals(500, human.balance());
  }

}
