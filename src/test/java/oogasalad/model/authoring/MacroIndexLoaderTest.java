package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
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
  void zonesIndexListsBlackjackUnoAndHoldemMacros() {
    List<MacroIndexItem> entries = MacroIndexLoader.load(MacroScopes.ZONES);
    assertEquals(3, entries.size());
    assertTrue(entries.stream().anyMatch(e -> "blackjack_zones.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "uno_zones.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "texas_holdem_zones.json".equals(e.file())));
  }

  @Test
  void playersIndexListsPvpAndVsDealerMacrosWithParameters() {
    List<MacroIndexItem> entries = MacroIndexLoader.load(MacroScopes.PLAYERS);
    assertEquals(2, entries.size());
    assertTrue(entries.stream().anyMatch(e -> "pvp_players.recipe.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "vs_dealer_players.recipe.json".equals(e.file())));
    for (MacroIndexItem e : entries) {
      assertEquals(1, e.parameters().size());
      assertEquals("kAis", e.parameters().get(0).key());
    }
  }

  @Test
  void poolsIndexListsPokerPotMacro() {
    List<MacroIndexItem> entries = MacroIndexLoader.load(MacroScopes.POOLS);
    assertEquals(1, entries.size());
    assertEquals("poker_pot.json", entries.get(0).file());
    assertTrue(entries.get(0).label().toLowerCase().contains("poker pot"));
  }

  @Test
  void paramsIndexListsBlackjackUnoAndPokerMacros() {
    List<MacroIndexItem> entries = MacroIndexLoader.load(MacroScopes.PARAMS);
    assertEquals(3, entries.size());
    assertTrue(entries.stream().anyMatch(e -> "blackjack_params.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "uno_params.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "poker_params.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> e.label().toLowerCase().contains("blackjack")));
    assertTrue(entries.stream().anyMatch(e -> e.label().toLowerCase().contains("uno")));
    assertTrue(entries.stream().anyMatch(e -> e.label().toLowerCase().contains("poker")));
  }

  @Test
  void phasesIndexListsBlackjackMacros() {
    List<MacroIndexItem> entries = MacroIndexLoader.load(MacroScopes.PHASES);
    assertEquals(8, entries.size());
    assertTrue(entries.stream().anyMatch(e -> "blackjack_setup_drawpile.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "blackjack_pvp_betting.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "blackjack_deal_players.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "blackjack_deal_dealer.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "blackjack_player_turn.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "blackjack_dealer_turn.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "blackjack_resolution.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "blackjack_run_standard_cleanup.json".equals(e.file())));

    MacroIndexItem setup =
        entries.stream()
            .filter(e -> "blackjack_setup_drawpile.json".equals(e.file()))
            .findFirst()
            .orElseThrow();
    assertEquals(2, setup.parameters().size());
    assertEquals("deck", setup.parameters().get(0).key());
    assertEquals(MacroParameterType.DECK_ID, setup.parameters().get(0).type());
    assertEquals("zone", setup.parameters().get(1).key());
    assertEquals(MacroParameterType.ZONE_ID, setup.parameters().get(1).type());

    for (String file : List.of("blackjack_deal_players.json", "blackjack_deal_dealer.json")) {
      MacroIndexItem deal =
          entries.stream().filter(e -> file.equals(e.file())).findFirst().orElseThrow();
      assertEquals(2, deal.parameters().size());
      assertEquals("numCards", deal.parameters().get(0).key());
      assertEquals(MacroParameterType.INTEGER, deal.parameters().get(0).type());
      assertEquals("face", deal.parameters().get(1).key());
      assertEquals(MacroParameterType.CHOICE, deal.parameters().get(1).type());
      assertIterableEquals(List.of("up", "down"), deal.parameters().get(1).options());
    }
  }
}
