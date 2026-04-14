package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class MacroIndexLoaderTest {

  @Test
  void decksIndexListsBlackjackAndUnoDeckMacros() {
    List<MacroIndexEntry> entries = MacroIndexLoader.load(MacroScopes.DECKS);
    assertEquals(2, entries.size());
    assertTrue(
        entries.stream().anyMatch(e -> "standard_blackjack_deck.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "standard_uno_deck.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> e.label().toLowerCase().contains("blackjack")));
    assertTrue(entries.stream().anyMatch(e -> e.label().toLowerCase().contains("uno")));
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
