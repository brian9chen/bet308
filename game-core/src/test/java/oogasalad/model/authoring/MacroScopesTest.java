package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import oogasalad.model.authoring.macro.MacroScopes;
import org.junit.jupiter.api.Test;

class MacroScopesTest {

  @Test
  void constants_useMacrosClasspathPrefix() {
    assertTrue(MacroScopes.META.startsWith("macros/"));
    assertEquals("macros/meta", MacroScopes.META);
    assertEquals("macros/decks", MacroScopes.DECKS);
    assertEquals("macros/zones", MacroScopes.ZONES);
    assertEquals("macros/players", MacroScopes.PLAYERS);
    assertEquals("macros/params", MacroScopes.PARAMS);
    assertEquals("macros/pools", MacroScopes.POOLS);
    assertEquals("macros/cardEffects", MacroScopes.CARD_EFFECTS);
    assertEquals("macros/phases", MacroScopes.PHASES);
  }
}
