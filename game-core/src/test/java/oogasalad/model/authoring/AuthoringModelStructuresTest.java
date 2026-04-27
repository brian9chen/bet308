package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.profile.AiProfile;
import oogasalad.model.authoring.profile.EngineProfile;
import oogasalad.model.authoring.profile.TableLayout;
import oogasalad.model.engine.effects.CardEffectTrigger;
import org.junit.jupiter.api.Test;

class AuthoringModelStructuresTest {

  @Test
  void phaseAndStepHelpers_exposeLiveListsAndSupportMutation() {
    Step.Action initial = new Step.Action("deal", Map.of("count", 2));
    List<Step> sourceSteps = new ArrayList<>(List.of(initial));
    Phase phase = new Phase(sourceSteps);

    sourceSteps.clear();
    assertEquals(1, phase.getSteps().size());
    assertSame(phase.getSteps(), phase.steps());

    Step.Action replacement = new Step.Action("flip", Map.of("zone", "discard"));
    phase.setStep(0, replacement);
    assertSame(replacement, phase.getSteps().getFirst());

    Step.If branch =
        new Step.If(
            "x > 0",
            new ArrayList<>(List.of(initial)),
            new ArrayList<>(List.of(replacement)));
    Step.ForEach loop =
        new Step.ForEach("players", "p", null, new ArrayList<>(List.of(branch)));
    Step.While whileLoop = new Step.While("keepGoing", new ArrayList<>(List.of(loop)));

    assertSame(branch.thenSteps(), branch.getThenSteps());
    assertSame(branch.elseSteps(), branch.getElseSteps());
    assertSame(loop.steps(), loop.getBodySteps());
    assertSame(whileLoop.steps(), whileLoop.getBodySteps());

    phase.removeStep(0);
    assertTrue(phase.getSteps().isEmpty());
    assertEquals(new Phase(List.of()), phase);
    assertEquals(new Phase(List.of()).hashCode(), phase.hashCode());
  }

  @Test
  void constructors_applyBackwardsCompatibleDefaults() {
    GameMeta meta = new GameMeta("Uno", "desc", 2, 4, "shedding", "uno.png");
    assertEquals(EngineProfile.GENERIC, meta.engineProfile());
    assertEquals(AiProfile.NONE, meta.aiProfile());
    assertEquals(TableLayout.ROWS, meta.tableLayout());

    ZoneDefinition zone = new ZoneDefinition("hand", null, Map.of(), "list", true);
    assertEquals(ZoneDefinition.EffectRole.NONE, zone.effectRole());

    GameDefinition base =
        new GameDefinition(
            Map.of("card", new CardTemplate("card", "Card", "suit", "7", "red", List.of(7), List.of(), "front", "back")),
            Map.of(),
            Map.of("hand", zone),
            Map.of(),
            new PlayerDefinition(null, "Player", "human", 25),
            Map.of(),
            List.of("play"),
            Map.of("play", new Phase(List.of())));
    assertTrue(base.cardEffects().isEmpty());
    assertNull(base.turnStructure());
    assertNull(base.aiStrategy());
    assertTrue(base.procedures().isEmpty());
    assertNull(base.meta());
    assertTrue(base.pools().isEmpty());
    assertNull(base.deckSource());
    assertTrue(base.rankValues().isEmpty());
    assertTrue(base.authoringZoneLayout().isEmpty());

    GameDefinition extended =
        new GameDefinition(
            Map.of(),
            Map.of(),
            Map.of(),
            Map.of(),
            new PlayerDefinition(null, "Player", "human", 0),
            Map.of(),
            List.of(),
            Map.of(),
            Map.of("7", new CardEffect(null, List.of())),
            new TurnStructure("roundRobin", "dir", "skip", "penalty", Map.of(), null, null, null),
            new AiStrategy("priorityMatch", Map.of()),
            Map.of("cleanup", new Procedure(List.of("zone"), List.of())),
            meta,
            Map.of("pot", new PoolDefinition("pot", 10)));
    assertEquals("priorityMatch", extended.aiStrategy().type());
    assertEquals("cleanup", extended.procedures().keySet().iterator().next());
    assertEquals("pot", extended.pools().keySet().iterator().next());
  }

  @Test
  void turnStructureAndCardEffectDescriptor_roundTripNestedRecords() {
    TurnStructure.DrawSpec drawSpec = new TurnStructure.DrawSpec("drawPile", "2", "up");
    TurnStructure.TurnAction action =
        new TurnStructure.TurnAction(drawSpec, "discardPile", "matches(top)", true, false, true);
    TurnStructure.WinCondition winCondition =
        new TurnStructure.WinCondition("highestScore", Map.of("pool", "pot"));
    TurnStructure.BustCondition bustCondition =
        new TurnStructure.BustCondition("handTotal('hand_Alice') > 21", "BUST");
    TurnStructure.DealerPhase dealerPhase =
        new TurnStructure.DealerPhase(true, "handTotal('dealer') < 17", "drawPile", "dealerHand");
    TurnStructure structure =
        new TurnStructure(
            "roundRobin",
            "direction",
            "skipNext",
            "drawPenalty",
            Map.of("playCard", action),
            winCondition,
            bustCondition,
            dealerPhase);

    assertSame(drawSpec, structure.turnActions().get("playCard").draw());
    assertEquals("discardPile", structure.turnActions().get("playCard").moveTo());
    assertTrue(structure.turnActions().get("playCard").triggerCardEffects());
    assertEquals("highestScore", structure.winCondition().type());
    assertEquals("BUST", structure.bustCondition().result());
    assertEquals("dealerHand", structure.dealerPhase().hand());

    CardEffect.EffectDescriptor descriptor =
        new CardEffect.EffectDescriptor("penaltyDraw", new LinkedHashMap<>(Map.of("amount", 4)));
    assertEquals(4, descriptor.intParam("amount", 0));
    assertEquals(9, descriptor.intParam("missing", 9));

    CardEffect effect = new CardEffect(CardEffectTrigger.ON_PLAY.jsonName(), List.of(descriptor));
    assertEquals(CardEffectTrigger.ON_PLAY.jsonName(), effect.trigger());
    assertEquals("penaltyDraw", effect.effects().getFirst().type());
  }
}
