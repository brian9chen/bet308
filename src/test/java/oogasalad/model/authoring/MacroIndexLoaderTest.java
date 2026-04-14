package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class MacroIndexLoaderTest {

  @Test
  void decksIndexListsBlackjackUnoAndPokerDeckMacros() {
    List<MacroIndexItem> entries = MacroIndexLoader.load(MacroScopes.DECKS);
    assertEquals(3, entries.size());
    assertTrue(
        entries.stream().anyMatch(e -> "standard_blackjack_deck.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "standard_uno_deck.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "standard_poker_deck.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> e.label().toLowerCase().contains("blackjack")));
    assertTrue(entries.stream().anyMatch(e -> e.label().toLowerCase().contains("uno")));
    assertTrue(entries.stream().anyMatch(e -> e.label().toLowerCase().contains("poker")));
  }

  @Test
  void zonesIndexIsEmpty() {
    assertTrue(MacroIndexLoader.load(MacroScopes.ZONES).isEmpty());
  }

  @Test
  void phasesIndexListsParameterizedSetupMacro() {
    List<MacroIndexItem> entries = MacroIndexLoader.load(MacroScopes.PHASES);
    assertEquals(1, entries.size());
    MacroIndexItem item = entries.get(0);
    assertEquals("blackjack_setup_drawpile.json", item.file());
    assertEquals(2, item.parameters().size());
    assertEquals("deck", item.parameters().get(0).key());
    assertEquals(MacroParameterType.DECK_ID, item.parameters().get(0).type());
    assertEquals("zone", item.parameters().get(1).key());
    assertEquals(MacroParameterType.ZONE_ID, item.parameters().get(1).type());
  }
}
