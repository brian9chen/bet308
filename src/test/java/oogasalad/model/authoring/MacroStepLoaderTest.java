package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MacroStepLoaderTest {

  @Test
  void blackjackSetupMatchesBlackjackJsonSetupPhase() throws Exception {
    String raw = MacroStepLoader.readClasspathText("/macros/phases/blackjack_setup_drawpile.json");
    String json =
        MacroTemplateSubstitutor.substitute(
            raw, Map.of("deck", "standard52", "zone", "drawPile"));
    List<Step> steps = MacroStepLoader.loadStepsFromJson(json);
    assertEquals(2, steps.size());
    Step.Action build = assertInstanceOf(Step.Action.class, steps.get(0));
    Step.Action shuffle = assertInstanceOf(Step.Action.class, steps.get(1));
    assertEquals("buildDeck", build.action());
    assertEquals("standard52", build.params().get("deck"));
    assertEquals("drawPile", build.params().get("zone"));
    assertEquals("shuffle", shuffle.action());
    assertEquals("drawPile", shuffle.params().get("zone"));
  }

  @Test
  void blackjackDealPlayersMacroSubstitutesAndParses() throws Exception {
    String raw = MacroStepLoader.readClasspathText("/macros/phases/blackjack_deal_players.json");
    String json =
        MacroTemplateSubstitutor.substitute(raw, Map.of("face", "up", "numCards", "2"));
    List<Step> steps = MacroStepLoader.loadStepsFromJson(json);
    assertEquals(1, steps.size());
    assertInstanceOf(Step.ForEach.class, steps.get(0));
  }

  @Test
  void blackjackDealDealerMacroSubstitutesAndParses() throws Exception {
    String raw = MacroStepLoader.readClasspathText("/macros/phases/blackjack_deal_dealer.json");
    String json =
        MacroTemplateSubstitutor.substitute(raw, Map.of("face", "down", "numCards", "1"));
    List<Step> steps = MacroStepLoader.loadStepsFromJson(json);
    assertEquals(1, steps.size());
    assertInstanceOf(Step.ForEach.class, steps.get(0));
  }

  @Test
  void pokerSetupLoadsAsActions() throws Exception {
    List<Step> steps = MacroStepLoader.loadStepsFromJson(
        MacroStepLoader.readClasspathText("/macros/phases/poker_setup.json"));
    assertInstanceOf(Step.Action.class, steps.get(0));
    assertEquals("resetPool", ((Step.Action) steps.get(0)).action());
    assertInstanceOf(Step.ForEach.class, steps.get(steps.size() - 1));
  }

  @Test
  void pokerPostBlindsLoadsAsActions() throws Exception {
    List<Step> steps = MacroStepLoader.loadStepsFromJson(
        MacroStepLoader.readClasspathText("/macros/phases/poker_post_blinds.json"));
    assertEquals(5, steps.size());
    assertInstanceOf(Step.Action.class, steps.get(0));
    assertEquals("compute", ((Step.Action) steps.get(0)).action());
  }

  @Test
  void pokerDealHoleCardsSubstitutesNumCards() throws Exception {
    String raw = MacroStepLoader.readClasspathText("/macros/phases/poker_deal_hole_cards.json");
    String json = MacroTemplateSubstitutor.substitute(raw, Map.of("numCards", "2"));
    List<Step> steps = MacroStepLoader.loadStepsFromJson(json);
    assertEquals(1, steps.size());
    Step.ForEach outer = assertInstanceOf(Step.ForEach.class, steps.get(0));
    assertEquals("range(2)", outer.target());
  }

  @Test
  void pokerBettingRoundSubstitutesSkipPhase() throws Exception {
    String raw = MacroStepLoader.readClasspathText("/macros/phases/poker_betting_round.json");
    String json = MacroTemplateSubstitutor.substitute(raw, Map.of("skipToPhase", "showdown"));
    List<Step> steps = MacroStepLoader.loadStepsFromJson(json);
    assertEquals(3, steps.size());
    assertInstanceOf(Step.Call.class, steps.get(0));
    assertInstanceOf(Step.Call.class, steps.get(1));
    assertInstanceOf(Step.If.class, steps.get(2));
  }

  @Test
  void pokerStreetSubstitutesParams() throws Exception {
    String raw = MacroStepLoader.readClasspathText("/macros/phases/poker_street.json");
    String json = MacroTemplateSubstitutor.substitute(
        raw, Map.of("cardsToDeal", "$params.flopCards", "skipToPhase", "showdown"));
    List<Step> steps = MacroStepLoader.loadStepsFromJson(json);
    assertEquals(2, steps.size());
    assertInstanceOf(Step.Call.class, steps.get(0));
    assertInstanceOf(Step.If.class, steps.get(1));
  }

  @Test
  void pokerShowdownLoadsAsIf() throws Exception {
    List<Step> steps = MacroStepLoader.loadStepsFromJson(
        MacroStepLoader.readClasspathText("/macros/phases/poker_showdown.json"));
    assertEquals(1, steps.size());
    assertInstanceOf(Step.If.class, steps.get(0));
  }

  @Test
  void pokerCleanupLoadsAsComputeThenCall() throws Exception {
    List<Step> steps = MacroStepLoader.loadStepsFromJson(
        MacroStepLoader.readClasspathText("/macros/phases/poker_cleanup.json"));
    assertEquals(2, steps.size());
    assertInstanceOf(Step.Action.class, steps.get(0));
    assertEquals("compute", ((Step.Action) steps.get(0)).action());
    assertInstanceOf(Step.Call.class, steps.get(1));
  }

  @Test
  void unoSetupMacroSubstitutesAndParses() throws Exception {
    String raw = MacroStepLoader.readClasspathText("/macros/phases/uno_setup.json");
    String json =
        MacroTemplateSubstitutor.substitute(
            raw, Map.of("deck", "unoDeck", "zone", "drawPile"));
    List<Step> steps = MacroStepLoader.loadStepsFromJson(json);
    assertEquals(8, steps.size());
    Step.Action build = assertInstanceOf(Step.Action.class, steps.get(0));
    assertEquals("buildDeck", build.action());
    assertEquals("unoDeck", build.params().get("deck"));
    assertEquals("drawPile", build.params().get("zone"));
  }

  @Test
  void unoInitialDealLoadsFromGameShape() throws Exception {
    List<Step> steps = MacroStepLoader.loadStepsFromJson(
        MacroStepLoader.readClasspathText("/macros/phases/uno_initial_deal.json"));
    assertEquals(3, steps.size());
    assertInstanceOf(Step.ForEach.class, steps.get(0));
  }

  @Test
  void unoPlayRoundLoadsAsWhileLoop() throws Exception {
    List<Step> steps = MacroStepLoader.loadStepsFromJson(
        MacroStepLoader.readClasspathText("/macros/phases/uno_play_round.json"));
    assertEquals(1, steps.size());
    assertInstanceOf(Step.While.class, steps.get(0));
  }

  @Test
  void unoResolutionLoadsAsForEach() throws Exception {
    List<Step> steps = MacroStepLoader.loadStepsFromJson(
        MacroStepLoader.readClasspathText("/macros/phases/uno_resolution.json"));
    assertEquals(1, steps.size());
    assertInstanceOf(Step.ForEach.class, steps.get(0));
  }

  @Test
  void unoRunStandardCleanupLoadsAsCall() throws Exception {
    List<Step> steps = MacroStepLoader.loadStepsFromJson(
        MacroStepLoader.readClasspathText("/macros/phases/uno_run_standard_cleanup.json"));
    assertEquals(1, steps.size());
    assertInstanceOf(Step.Call.class, steps.get(0));
    assertEquals("standardCleanup", ((Step.Call) steps.get(0)).procedure());
  }
}
