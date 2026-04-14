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
  void phasesIndexListsBlackjackPokerAndUnoMacros() {
    List<MacroIndexItem> entries = MacroIndexLoader.load(MacroScopes.PHASES);
    assertEquals(19, entries.size());

    // Blackjack macros
    assertTrue(entries.stream().anyMatch(e -> "blackjack_setup_drawpile.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "blackjack_pvp_betting.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "blackjack_deal_players.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "blackjack_deal_dealer.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "blackjack_player_turn.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "blackjack_dealer_turn.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "blackjack_resolution.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "blackjack_run_standard_cleanup.json".equals(e.file())));

    // Poker macros
    assertTrue(entries.stream().anyMatch(e -> "poker_setup.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "poker_post_blinds.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "poker_betting_round.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "poker_street.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "poker_showdown.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "poker_cleanup.json".equals(e.file())));

    // UNO macros
    assertTrue(entries.stream().anyMatch(e -> "uno_setup.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "uno_initial_deal.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "uno_play_round.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "uno_resolution.json".equals(e.file())));
    assertTrue(entries.stream().anyMatch(e -> "uno_run_standard_cleanup.json".equals(e.file())));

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

    MacroIndexItem bettingRound =
        entries.stream()
            .filter(e -> "poker_betting_round.json".equals(e.file()))
            .findFirst()
            .orElseThrow();
    assertEquals(1, bettingRound.parameters().size());
    assertEquals("skipToPhase", bettingRound.parameters().get(0).key());
    assertEquals(MacroParameterType.PHASE_NAME, bettingRound.parameters().get(0).type());

    MacroIndexItem street =
        entries.stream()
            .filter(e -> "poker_street.json".equals(e.file()))
            .findFirst()
            .orElseThrow();
    assertEquals(2, street.parameters().size());
    assertEquals("cardsToDeal", street.parameters().get(0).key());
    assertEquals("skipToPhase", street.parameters().get(1).key());
    assertEquals(MacroParameterType.PHASE_NAME, street.parameters().get(1).type());

    for (String noParamFile : List.of(
        "poker_setup.json", "poker_post_blinds.json",
        "poker_showdown.json", "poker_cleanup.json")) {
      MacroIndexItem item =
          entries.stream().filter(e -> noParamFile.equals(e.file())).findFirst().orElseThrow();
      assertTrue(item.parameters().isEmpty(), noParamFile + " should have no parameters");
    }

    MacroIndexItem unoSetup =
        entries.stream()
            .filter(e -> "uno_setup.json".equals(e.file()))
            .findFirst()
            .orElseThrow();
    assertEquals(2, unoSetup.parameters().size());
    assertEquals("deck", unoSetup.parameters().get(0).key());
    assertEquals(MacroParameterType.DECK_ID, unoSetup.parameters().get(0).type());
    assertEquals("zone", unoSetup.parameters().get(1).key());
    assertEquals(MacroParameterType.ZONE_ID, unoSetup.parameters().get(1).type());

    for (String noParamFile :
        List.of("uno_initial_deal.json", "uno_play_round.json", "uno_resolution.json",
            "uno_run_standard_cleanup.json")) {
      MacroIndexItem item =
          entries.stream().filter(e -> noParamFile.equals(e.file())).findFirst().orElseThrow();
      assertTrue(item.parameters().isEmpty(), noParamFile + " should have no parameters");
    }
  }
}
