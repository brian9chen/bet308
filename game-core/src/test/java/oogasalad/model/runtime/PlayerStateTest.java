package oogasalad.model.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PlayerStateTest {

  @Test
  void nullRoleAndType_defaultToPlayerAndHuman() {
    PlayerState p = new PlayerState("p1", null, null, 0);
    assertEquals("Player", p.role());
    assertEquals("human", p.type());
  }

  @Test
  void addBalance_andSetters() {
    PlayerState p = new PlayerState("p1", "Player", "human", 100);
    p.addBalance(-30);
    assertEquals(70, p.balance());
    p.setBalance(5);
    assertEquals(5, p.balance());
    p.setCurrentBet(2);
    assertEquals(2, p.currentBet());
    p.setScore(10);
    p.addScore(3);
    assertEquals(13, p.score());
  }

  @Test
  void active_defaultsTrue_canToggle() {
    PlayerState p = new PlayerState("p1", "Player", "ai", 0);
    assertTrue(p.isActive());
    p.setActive(false);
    assertFalse(p.isActive());
  }

  @Test
  void nullPlayerId_throws() {
    assertThrows(NullPointerException.class, () -> new PlayerState(null, "r", "t", 0));
  }

  @Test
  void toString_containsIdAndBalance() {
    PlayerState p = new PlayerState("Alice", "Player", "human", 99);
    String s = p.toString();
    assertTrue(s.contains("Alice"));
    assertTrue(s.contains("balance=99"));
  }
}
