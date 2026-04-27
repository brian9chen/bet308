package oogasalad.model.runtime.battle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BattleCardStateTest {

  @Test
  void constructor_RejectsNonPositiveHp() {
    assertThrows(IllegalArgumentException.class, () -> new BattleCardState("c1", 0));
    assertThrows(IllegalArgumentException.class, () -> new BattleCardState("c1", -5));
  }

  @Test
  void damage_ClampsAtZero_AndReportsActualDamage() {
    BattleCardState s = new BattleCardState("c1", 30);
    assertEquals(20, s.damage(20));
    assertEquals(10, s.currentHp());
    assertEquals(10, s.damage(50));
    assertEquals(0, s.currentHp());
    assertTrue(s.isFainted());
    assertEquals(0, s.damage(10), "damaging fainted is a no-op");
  }

  @Test
  void heal_CapsAtMaxHp() {
    BattleCardState s = new BattleCardState("c1", 30);
    s.damage(20);
    assertEquals(20, s.heal(50));
    assertEquals(30, s.currentHp());
    assertEquals(0, s.heal(5), "healing at full HP is a no-op");
  }

  @Test
  void heal_FaintedCardIsNoOp() {
    BattleCardState s = new BattleCardState("c1", 30);
    s.damage(30);
    assertEquals(0, s.heal(50));
    assertEquals(0, s.currentHp());
  }

  @Test
  void statusEffects_AddRemoveAndQuery() {
    BattleCardState s = new BattleCardState("c1", 30);
    assertFalse(s.hasStatus(StatusEffect.POISON));
    assertTrue(s.addStatus(StatusEffect.POISON));
    assertFalse(s.addStatus(StatusEffect.POISON), "second add is no-op");
    assertTrue(s.hasStatus(StatusEffect.POISON));
    assertTrue(s.removeStatus(StatusEffect.POISON));
    assertFalse(s.removeStatus(StatusEffect.POISON));
  }

  @Test
  void statStages_ClampedToCanonicalRange() {
    BattleCardState s = new BattleCardState("c1", 30);
    s.adjustStatStage("atk", 10);
    assertEquals(6, s.statStage("atk"));
    s.adjustStatStage("atk", -100);
    assertEquals(-6, s.statStage("atk"));
  }

  @Test
  void resetForNewBattle_RestoresHpAndClearsState() {
    BattleCardState s = new BattleCardState("c1", 30);
    s.damage(20);
    s.addStatus(StatusEffect.BURN);
    s.adjustStatStage("def", -2);
    s.resetForNewBattle();
    assertEquals(30, s.currentHp());
    assertFalse(s.hasStatus(StatusEffect.BURN));
    assertEquals(0, s.statStage("def"));
  }
}
