package oogasalad.view.betting;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ChipStyleResolverTest {

  @Test
  void chipToneClassForValue_lowTier() {
    assertEquals("chip-tone-low", ChipStyleResolver.chipToneClassForValue(0));
    assertEquals("chip-tone-low", ChipStyleResolver.chipToneClassForValue(4));
  }

  @Test
  void chipToneClassForValue_midTier() {
    assertEquals("chip-tone-mid", ChipStyleResolver.chipToneClassForValue(5));
    assertEquals("chip-tone-mid", ChipStyleResolver.chipToneClassForValue(19));
  }

  @Test
  void chipToneClassForValue_highTier() {
    assertEquals("chip-tone-high", ChipStyleResolver.chipToneClassForValue(20));
    assertEquals("chip-tone-high", ChipStyleResolver.chipToneClassForValue(99));
  }

  @Test
  void chipToneClassForValue_premiumTier() {
    assertEquals("chip-tone-premium", ChipStyleResolver.chipToneClassForValue(100));
    assertEquals("chip-tone-premium", ChipStyleResolver.chipToneClassForValue(499));
  }

  @Test
  void chipToneClassForValue_jackpotTier() {
    assertEquals("chip-tone-jackpot", ChipStyleResolver.chipToneClassForValue(500));
    assertEquals("chip-tone-jackpot", ChipStyleResolver.chipToneClassForValue(1_000_000));
  }
}
