package oogasalad.model.authoring.macro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.Step;
import org.junit.jupiter.api.Test;

class MacroStepLoaderTest {

  @Test
  void loadStepsFromJson_BlackjackSetupWithDeckZoneSubs_BuildAndShuffleAsExpected() throws Exception {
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
  void loadStepsFromJson_BlackjackDealPlayersSubstituted_YieldsForEach() throws Exception {
    String raw = MacroStepLoader.readClasspathText("/macros/phases/blackjack_deal_players.json");
    String json =
        MacroTemplateSubstitutor.substitute(raw, Map.of("face", "up", "numCards", "2"));
    List<Step> steps = MacroStepLoader.loadStepsFromJson(json);
    assertEquals(1, steps.size());
    assertInstanceOf(Step.ForEach.class, steps.get(0));
  }

  @Test
  void loadStepsFromJson_BlackjackDealerSubstituted_YieldsForEach() throws Exception {
    String raw = MacroStepLoader.readClasspathText("/macros/phases/blackjack_deal_dealer.json");
    String json =
        MacroTemplateSubstitutor.substitute(raw, Map.of("face", "down", "numCards", "1"));
    List<Step> steps = MacroStepLoader.loadStepsFromJson(json);
    assertEquals(1, steps.size());
    assertInstanceOf(Step.ForEach.class, steps.get(0));
  }

  @Test
  void loadStepsFromJson_PokerSetupJson_ResetsPoolAndForEach() throws Exception {
    List<Step> steps = MacroStepLoader.loadStepsFromJson(
        MacroStepLoader.readClasspathText("/macros/phases/poker_setup.json"));
    assertInstanceOf(Step.Action.class, steps.get(0));
    assertEquals("resetPool", ((Step.Action) steps.get(0)).action());
    assertInstanceOf(Step.ForEach.class, steps.get(steps.size() - 1));
  }

  @Test
  void loadStepsFromJson_PokerPostBlindsJson_FiveActionSteps() throws Exception {
    List<Step> steps = MacroStepLoader.loadStepsFromJson(
        MacroStepLoader.readClasspathText("/macros/phases/poker_post_blinds.json"));
    assertEquals(5, steps.size());
    assertInstanceOf(Step.Action.class, steps.get(0));
    assertEquals("compute", ((Step.Action) steps.get(0)).action());
  }

  @Test
  void loadStepsFromJson_PokerHoleCardsWithNumCards_ForEachOverRange() throws Exception {
    String raw = MacroStepLoader.readClasspathText("/macros/phases/poker_deal_hole_cards.json");
    String json = MacroTemplateSubstitutor.substitute(raw, Map.of("numCards", "2"));
    List<Step> steps = MacroStepLoader.loadStepsFromJson(json);
    assertEquals(1, steps.size());
    Step.ForEach outer = assertInstanceOf(Step.ForEach.class, steps.get(0));
    assertEquals("range(2)", outer.target());
  }

  @Test
  void loadStepsFromJson_PokerBettingWithSkipPhase_ThreeCallAndIf() throws Exception {
    String raw = MacroStepLoader.readClasspathText("/macros/phases/poker_betting_round.json");
    String json = MacroTemplateSubstitutor.substitute(raw, Map.of("skipToPhase", "showdown"));
    List<Step> steps = MacroStepLoader.loadStepsFromJson(json);
    assertEquals(3, steps.size());
    assertInstanceOf(Step.Call.class, steps.get(0));
    assertInstanceOf(Step.Call.class, steps.get(1));
    assertInstanceOf(Step.If.class, steps.get(2));
  }

  @Test
  void loadStepsFromJson_PokerStreetWithParams_CallThenIf() throws Exception {
    String raw = MacroStepLoader.readClasspathText("/macros/phases/poker_street.json");
    String json = MacroTemplateSubstitutor.substitute(
        raw, Map.of("cardsToDeal", "$params.flopCards", "skipToPhase", "showdown"));
    List<Step> steps = MacroStepLoader.loadStepsFromJson(json);
    assertEquals(2, steps.size());
    assertInstanceOf(Step.Call.class, steps.get(0));
    assertInstanceOf(Step.If.class, steps.get(1));
  }

  @Test
  void loadStepsFromJson_PokerShowdown_SingleIfStep() throws Exception {
    List<Step> steps = MacroStepLoader.loadStepsFromJson(
        MacroStepLoader.readClasspathText("/macros/phases/poker_showdown.json"));
    assertEquals(1, steps.size());
    assertInstanceOf(Step.If.class, steps.get(0));
  }

  @Test
  void loadStepsFromJson_PokerCleanup_ComputeAndCall() throws Exception {
    List<Step> steps = MacroStepLoader.loadStepsFromJson(
        MacroStepLoader.readClasspathText("/macros/phases/poker_cleanup.json"));
    assertEquals(2, steps.size());
    assertInstanceOf(Step.Action.class, steps.get(0));
    assertEquals("compute", ((Step.Action) steps.get(0)).action());
    assertInstanceOf(Step.Call.class, steps.get(1));
  }

  @Test
  void loadStepsFromJson_UnoSetupWithSubstitutions_EightStepSequence() throws Exception {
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
  void loadStepsFromJson_UnoInitialDeal_SixForEachOrActions() throws Exception {
    List<Step> steps = MacroStepLoader.loadStepsFromJson(
        MacroStepLoader.readClasspathText("/macros/phases/uno_initial_deal.json"));
    assertEquals(6, steps.size());
    assertInstanceOf(Step.ForEach.class, steps.get(0));
  }

  @Test
  void loadStepsFromJson_UnoPlayRound_SingleWhileStep() throws Exception {
    List<Step> steps = MacroStepLoader.loadStepsFromJson(
        MacroStepLoader.readClasspathText("/macros/phases/uno_play_round.json"));
    assertEquals(1, steps.size());
    assertInstanceOf(Step.While.class, steps.get(0));
  }

  @Test
  void loadStepsFromJson_UnoResolution_SingleForEach() throws Exception {
    List<Step> steps = MacroStepLoader.loadStepsFromJson(
        MacroStepLoader.readClasspathText("/macros/phases/uno_resolution.json"));
    assertEquals(1, steps.size());
    assertInstanceOf(Step.ForEach.class, steps.get(0));
  }

  @Test
  void loadStepsFromJson_UnoRunStandardCleanup_SingleCallProcedure() throws Exception {
    List<Step> steps = MacroStepLoader.loadStepsFromJson(
        MacroStepLoader.readClasspathText("/macros/phases/uno_run_standard_cleanup.json"));
    assertEquals(1, steps.size());
    assertInstanceOf(Step.Call.class, steps.get(0));
    assertEquals("standardCleanup", ((Step.Call) steps.get(0)).procedure());
  }
}
