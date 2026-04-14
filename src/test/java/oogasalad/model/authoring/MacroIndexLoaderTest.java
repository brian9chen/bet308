package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class MacroIndexLoaderTest {

  @Test
  void decksIndexListsBlackjackDeckMacro() {
    List<MacroIndexEntry> entries = MacroIndexLoader.load(MacroScopes.DECKS);
    assertEquals(1, entries.size());
    assertEquals("standard_blackjack_deck.json", entries.get(0).file());
    assertTrue(entries.get(0).label().toLowerCase().contains("blackjack"));
  }

  @Test
  void zonesIndexIsEmpty() {
    assertTrue(MacroIndexLoader.load(MacroScopes.ZONES).isEmpty());
  }

  @Test
  void phasesIndexListsSetupMacro() {
    List<MacroIndexEntry> entries = MacroIndexLoader.load(MacroScopes.PHASES);
    assertEquals(1, entries.size());
    assertEquals("blackjack_setup_drawpile.json", entries.get(0).file());
  }
}
