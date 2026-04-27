package oogasalad.model.runtime.battle;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TypeEffectivenessTest {

  private static final double EPS = 1e-9;

  @Test
  void multiplier_CoreMatchups() {
    assertEquals(2.0, TypeEffectiveness.multiplier("fire", "grass"), EPS);
    assertEquals(0.5, TypeEffectiveness.multiplier("fire", "water"), EPS);
    assertEquals(2.0, TypeEffectiveness.multiplier("water", "fire"), EPS);
    assertEquals(2.0, TypeEffectiveness.multiplier("electric", "water"), EPS);
    assertEquals(0.5, TypeEffectiveness.multiplier("electric", "grass"), EPS);
  }

  @Test
  void multiplier_NeutralByDefault() {
    assertEquals(1.0, TypeEffectiveness.multiplier("normal", "fire"), EPS);
    assertEquals(1.0, TypeEffectiveness.multiplier("fire", "electric"), EPS);
  }

  @Test
  void multiplier_NullOrUnknownReturnsNeutral() {
    assertEquals(1.0, TypeEffectiveness.multiplier(null, "fire"), EPS);
    assertEquals(1.0, TypeEffectiveness.multiplier("fire", null), EPS);
    assertEquals(1.0, TypeEffectiveness.multiplier("psychic", "ghost"), EPS);
  }

  @Test
  void stab_AppliesWhenAttackerSharesType() {
    assertEquals(1.5, TypeEffectiveness.stab("fire", "fire"), EPS);
    assertEquals(1.0, TypeEffectiveness.stab("fire", "water"), EPS);
    assertEquals(1.0, TypeEffectiveness.stab(null, "fire"), EPS);
  }

  @Test
  void caseInsensitive() {
    assertEquals(2.0, TypeEffectiveness.multiplier("FIRE", "Grass"), EPS);
    assertEquals(1.5, TypeEffectiveness.stab("Water", "WATER"), EPS);
  }
}
