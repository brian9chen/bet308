package oogasalad.model.authoring.macro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class MacroIndexLoaderTest {

  @Test
  void load_UnknownScopePath_EmptyList() {
    assertTrue(MacroIndexLoader.load("macros/nonexistent").isEmpty(),
        "missing scope should yield empty list");
  }

  @Test
  void load_DecksScope_ThreeStandardDeckFilesPresent() {
    List<MacroIndexItem> entries = MacroIndexLoader.load(MacroScopes.DECKS);
    Set<String> files = fileSet(entries);
    assertEquals(3, entries.size(), "expected 3 deck macros");
    assertTrue(files.contains("standard_blackjack_deck.json"), "missing blackjack deck");
    assertTrue(files.contains("standard_uno_deck.json"), "missing UNO deck");
    assertTrue(files.contains("standard_poker_deck.json"), "missing poker deck");
  }

  @Test
  void load_ZonesScope_ThreeLayoutMacroFilesPresent() {
    List<MacroIndexItem> entries = MacroIndexLoader.load(MacroScopes.ZONES);
    Set<String> files = fileSet(entries);
    assertEquals(3, entries.size(), "expected 3 zone macros");
    assertTrue(files.contains("blackjack_zones.json"), "missing blackjack zones");
    assertTrue(files.contains("uno_zones.json"), "missing UNO zones");
    assertTrue(files.contains("texas_holdem_zones.json"), "missing Texas Hold'em zones");
  }

  @Test
  void load_PlayersScope_TwoRecipesWithKaisParameter() {
    List<MacroIndexItem> entries = MacroIndexLoader.load(MacroScopes.PLAYERS);
    assertEquals(2, entries.size(), "expected 2 player macros");
    Set<String> files = fileSet(entries);
    assertTrue(files.contains("pvp_players.recipe.json"), "missing pvp recipe");
    assertTrue(files.contains("vs_dealer_players.recipe.json"), "missing vsDealer recipe");
    for (MacroIndexItem e : entries) {
      assertEquals(1, e.parameters().size(), e.file() + " should have 1 param");
      assertEquals("kAis", e.parameters().get(0).key());
    }
  }

  @Test
  void load_PoolsScope_SingleLabeledPokerPotMacro() {
    List<MacroIndexItem> entries = MacroIndexLoader.load(MacroScopes.POOLS);
    assertEquals(1, entries.size(), "expected 1 pool macro");
    assertEquals("poker_pot.json", entries.get(0).file());
    assertTrue(entries.get(0).label().toLowerCase().contains("poker pot"),
        "label should mention poker pot");
  }

  @Test
  void load_ParamsScope_ThreeParamMacroFilesPresent() {
    List<MacroIndexItem> entries = MacroIndexLoader.load(MacroScopes.PARAMS);
    Set<String> files = fileSet(entries);
    assertEquals(3, entries.size(), "expected 3 param macros");
    assertTrue(files.contains("blackjack_params.json"), "missing blackjack params");
    assertTrue(files.contains("uno_params.json"), "missing UNO params");
    assertTrue(files.contains("poker_params.json"), "missing poker params");
  }

  @Test
  void load_PhasesScope_ExpectedFileSetsAndParamShapes() {
    List<MacroIndexItem> entries = MacroIndexLoader.load(MacroScopes.PHASES);
    Set<String> files = fileSet(entries);
    assertEquals(20, entries.size(), "expected 20 phase macros");

    List<String> expectedBlackjack = List.of(
        "blackjack_setup_drawpile.json", "blackjack_pvp_betting.json",
        "blackjack_deal_players.json", "blackjack_deal_dealer.json",
        "blackjack_player_turn.json", "blackjack_dealer_turn.json",
        "blackjack_resolution.json", "blackjack_run_standard_cleanup.json");
    List<String> expectedPoker = List.of(
        "poker_setup.json", "poker_post_blinds.json", "poker_deal_hole_cards.json",
        "poker_betting_round.json", "poker_street.json", "poker_showdown.json",
        "poker_cleanup.json");
    List<String> expectedUno = List.of(
        "uno_setup.json", "uno_initial_deal.json", "uno_play_round.json",
        "uno_resolution.json", "uno_run_standard_cleanup.json");

    for (String f : expectedBlackjack) {
      assertTrue(files.contains(f), "missing blackjack macro: " + f);
    }
    for (String f : expectedPoker) {
      assertTrue(files.contains(f), "missing poker macro: " + f);
    }
    for (String f : expectedUno) {
      assertTrue(files.contains(f), "missing UNO macro: " + f);
    }

    assertSetupParameters(entries, "blackjack_setup_drawpile.json",
        "deck", MacroParameterType.DECK_ID, "zone", MacroParameterType.ZONE_ID);

    for (String file : List.of("blackjack_deal_players.json", "blackjack_deal_dealer.json")) {
      MacroIndexItem deal = findByFile(entries, file);
      assertEquals(2, deal.parameters().size(), file + " param count");
      assertEquals("numCards", deal.parameters().get(0).key());
      assertEquals(MacroParameterType.INTEGER, deal.parameters().get(0).type());
      assertEquals("face", deal.parameters().get(1).key());
      assertEquals(MacroParameterType.CHOICE, deal.parameters().get(1).type());
      assertIterableEquals(List.of("up", "down"), deal.parameters().get(1).options());
    }

    MacroIndexItem holeCards = findByFile(entries, "poker_deal_hole_cards.json");
    assertEquals(1, holeCards.parameters().size(), "hole cards param count");
    assertEquals("numCards", holeCards.parameters().get(0).key());
    assertEquals(MacroParameterType.INTEGER, holeCards.parameters().get(0).type());

    MacroIndexItem bettingRound = findByFile(entries, "poker_betting_round.json");
    assertEquals(1, bettingRound.parameters().size());
    assertEquals("skipToPhase", bettingRound.parameters().get(0).key());
    assertEquals(MacroParameterType.PHASE_NAME, bettingRound.parameters().get(0).type());

    MacroIndexItem street = findByFile(entries, "poker_street.json");
    assertEquals(2, street.parameters().size());
    assertEquals("cardsToDeal", street.parameters().get(0).key());
    assertEquals(MacroParameterType.STRING, street.parameters().get(0).type());
    assertEquals("skipToPhase", street.parameters().get(1).key());
    assertEquals(MacroParameterType.PHASE_NAME, street.parameters().get(1).type());

    for (String noParamFile : List.of(
        "poker_setup.json", "poker_post_blinds.json",
        "poker_showdown.json", "poker_cleanup.json")) {
      assertTrue(findByFile(entries, noParamFile).parameters().isEmpty(),
          noParamFile + " should have no parameters");
    }

    assertSetupParameters(entries, "uno_setup.json",
        "deck", MacroParameterType.DECK_ID, "zone", MacroParameterType.ZONE_ID);

    for (String noParamFile :
        List.of("uno_initial_deal.json", "uno_play_round.json", "uno_resolution.json",
            "uno_run_standard_cleanup.json")) {
      assertTrue(findByFile(entries, noParamFile).parameters().isEmpty(),
          noParamFile + " should have no parameters");
    }
  }

  @Test
  void load_PhasesScope_MacroGameTagMatchesFilePrefix() {
    List<MacroIndexItem> entries = MacroIndexLoader.load(MacroScopes.PHASES);
    for (MacroIndexItem e : entries) {
      if (e.file().startsWith("blackjack_")) {
        assertEquals("Blackjack", e.game(), e.file() + " should be tagged Blackjack");
      } else if (e.file().startsWith("poker_")) {
        assertEquals("Poker", e.game(), e.file() + " should be tagged Poker");
      } else if (e.file().startsWith("uno_")) {
        assertEquals("UNO", e.game(), e.file() + " should be tagged UNO");
      }
    }
  }

  // --- helpers ---

  private static Set<String> fileSet(List<MacroIndexItem> items) {
    return items.stream().map(MacroIndexItem::file).collect(Collectors.toSet());
  }

  private static MacroIndexItem findByFile(List<MacroIndexItem> items, String file) {
    return items.stream().filter(e -> file.equals(e.file())).findFirst().orElseThrow();
  }

  private static void assertSetupParameters(
      List<MacroIndexItem> items, String file,
      String key0, MacroParameterType type0,
      String key1, MacroParameterType type1) {
    MacroIndexItem item = findByFile(items, file);
    assertEquals(2, item.parameters().size(), file + " should have 2 params");
    assertEquals(key0, item.parameters().get(0).key());
    assertEquals(type0, item.parameters().get(0).type());
    assertEquals(key1, item.parameters().get(1).key());
    assertEquals(type1, item.parameters().get(1).type());
  }
}
