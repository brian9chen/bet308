package oogasalad.model.interpreter.actions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.authoring.CardEffect;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.Step;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.engine.effects.CardEffectContext;
import oogasalad.model.engine.effects.CardEffectEngine;
import oogasalad.model.engine.effects.CardEffectHandler;
import oogasalad.model.engine.effects.CardEffectRegistry;
import oogasalad.model.engine.effects.CardEffectTrigger;
import oogasalad.model.engine.effects.CardEffectTypeDescriptor;
import oogasalad.model.interpreter.ActionExecutor;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ActionContextTest {

  private static final String CARD_TYPE_ID = "red7";

  private GameState state;
  private ExpressionEvaluator evaluator;
  private ActionExecutor executor;
  private List<CardEffectContext> firedEffects;
  private List<Step> enqueuedSteps;
  private ActionContext context;

  @BeforeEach
  void setUp() {
    Map<String, CardTemplate> cardTypes =
        Map.of(
            CARD_TYPE_ID,
            new CardTemplate(
                CARD_TYPE_ID, "Red 7", "hearts", "7", "red", List.of(7), List.of(), "front", "back"));
    Map<String, ZoneDefinition> zones = new LinkedHashMap<>();
    zones.put("drawPile", new ZoneDefinition("drawPile", null, Map.of(), "stack", false));
    zones.put(
        "hand",
        new ZoneDefinition("hand", null, Map.of(), "list", true, ZoneDefinition.EffectRole.HAND));
    zones.put(
        "playZone",
        new ZoneDefinition("playZone", null, Map.of(), "stack", false, ZoneDefinition.EffectRole.PLAY));
    zones.put(
        "discardPile",
        new ZoneDefinition(
            "discardPile", null, Map.of(), "stack", false, ZoneDefinition.EffectRole.DISCARD));

    CardEffect rankEffect =
        new CardEffect(
            null,
            List.of(new CardEffect.EffectDescriptor("capture", Map.of("amount", "4", "enabled", "true"))));
    GameDefinition definition =
        new GameDefinition(
            cardTypes,
            Map.of(),
            zones,
            Map.of(),
            new PlayerDefinition(null, "Player", "human", 100),
            Map.of(),
            List.of(),
            Map.of(),
            Map.of("7", rankEffect),
            null,
            null,
            Map.of(),
            null,
            Map.of());

    state = new GameState(definition, List.of("Alice"), new Random(1));
    state.setActivePlayerId("Alice");
    state.setVariable("drawCount", 2);
    state.setVariable("targetPlayer", "Alice");
    state.setVariable("maxLimit", 10);
    state.setVariable("ratio", 2.5);
    state.setParam("minBet", 5);
    state.setParam("maxBet", "$maxLimit");

    evaluator = new ExpressionEvaluator(state);
    executor = mock(ActionExecutor.class);
    firedEffects = new ArrayList<>();
    enqueuedSteps = new ArrayList<>();
    context =
        new ActionContext(
            state,
            evaluator,
            new CardEffectEngine(capturingRegistry()),
            executor,
            enqueuedSteps::add);
  }

  @Test
  void resolveHelpers_andClampToBetLimits_coverNumericStringAndFallbackCases() {
    assertNull(context.resolveString(null));
    assertEquals("hand_Alice", context.resolveString("hand_$targetPlayer"));

    assertEquals(7, context.resolveInt(7, 0));
    assertEquals(2, context.resolveInt("$drawCount", 0));
    state.setVariable("stringCount", 6);
    assertEquals(6, context.resolveInt("$stringCount", 0));
    assertEquals(9, context.resolveInt("not-a-number", 9));

    assertEquals(2.5, context.resolveDouble("$ratio", 0.0));
    assertEquals(3.5, context.resolveDouble(3.5, 0.0));
    assertEquals(1.25, context.resolveDouble("bad", 1.25));

    assertEquals(5, context.clampToBetLimits(1));
    assertEquals(10, context.clampToBetLimits(20));
    assertEquals(7, context.clampToBetLimits(7));
  }

  @Test
  void executeTurnDraw_movesCardsToTarget_andResolvesExpressionAmount() {
    state.zone("drawPile").addToTop(new CardInstance("c1", CARD_TYPE_ID, false));
    state.zone("drawPile").addToTop(new CardInstance("c2", CARD_TYPE_ID, false));

    context.executeTurnDraw(
        new oogasalad.model.authoring.TurnStructure.DrawSpec("drawPile", "$drawCount", "up"),
        "hand_Alice");

    assertTrue(state.zone("drawPile").isEmpty());
    assertEquals(2, state.zone("hand_Alice").size());
    assertTrue(state.zone("hand_Alice").get(0).isFaceUp());
    assertTrue(state.zone("hand_Alice").get(1).isFaceUp());
  }

  @Test
  void resolveAndAutoFireCardEffects_buildExpectedContextsForPlayDrawAndDiscard() {
    CardInstance played = new CardInstance("play-1", CARD_TYPE_ID, true);
    state.zone("playZone").addToTop(played);

    context.resolveCardEffects("playZone");
    context.fireAutoTriggerForArrival(played, "drawPile", "hand_Alice");
    context.fireAutoTriggerForArrival(played, "hand_Alice", "discardPile");

    assertEquals(3, firedEffects.size());
    assertEquals(CardEffectTrigger.ON_PLAY, firedEffects.get(0).trigger());
    assertEquals("playZone", firedEffects.get(0).targetZoneId());
    assertEquals(CardEffectTrigger.ON_DRAW, firedEffects.get(1).trigger());
    assertEquals("drawPile", firedEffects.get(1).sourceZoneId());
    assertEquals("hand_Alice", firedEffects.get(1).targetZoneId());
    assertEquals(CardEffectTrigger.ON_DISCARD, firedEffects.get(2).trigger());
    assertEquals("discardPile", firedEffects.get(2).targetZoneId());

    CardEffectContext captured = firedEffects.getFirst();
    assertSame(state, captured.state());
    assertSame(evaluator, captured.evaluator());
    assertSame(executor, captured.executor());
    assertEquals(4, captured.intParam("amount", 0));
    assertTrue(captured.booleanParam("enabled", false));
    assertEquals("4", captured.stringParam("amount", "0"));

    assertEquals(3, enqueuedSteps.size());
    assertTrue(enqueuedSteps.getFirst() instanceof Step.Action);
  }

  @Test
  void findCardAcrossZones_andFireEffectForRank_coverLookupAndNullCardCases() {
    CardInstance card = new CardInstance("draw-1", CARD_TYPE_ID, false);
    state.zone("drawPile").addToTop(card);

    assertSame(card, context.findCardAcrossZones("draw-1"));
    assertSame(card, context.findCardAcrossZones(CARD_TYPE_ID));
    assertNull(context.findCardAcrossZones("missing"));

    context.fireCardEffect(null, CardEffectTrigger.ON_PLAY, null, "playZone");
    assertTrue(firedEffects.isEmpty());

    context.fireEffectForRank("7", CardEffectTrigger.ON_PLAY);
    assertEquals(1, firedEffects.size());
    assertNull(firedEffects.getFirst().card());
    assertEquals("Alice", firedEffects.getFirst().actingPlayerId());

    context.fireEffectForRank("missing", CardEffectTrigger.ON_PLAY);
    assertEquals(1, firedEffects.size());
    context.setStepEnqueuer(null);
    int enqueuedBefore = enqueuedSteps.size();
    context.fireEffectForRank("7", CardEffectTrigger.ON_PLAY);
    assertEquals(2, firedEffects.size());
    assertEquals(enqueuedBefore, enqueuedSteps.size());
  }

  private CardEffectRegistry capturingRegistry() {
    CardEffectRegistry registry = new CardEffectRegistry();
    registry.register(
        new CardEffectHandler() {
          @Override
          public CardEffectTypeDescriptor describe() {
            return new CardEffectTypeDescriptor(
                "capture",
                "Capture",
                "records contexts for tests",
                java.util.Set.of(
                    CardEffectTrigger.ON_PLAY,
                    CardEffectTrigger.ON_DRAW,
                    CardEffectTrigger.ON_DISCARD),
                List.of());
          }

          @Override
          public void apply(CardEffectContext ctx) {
            firedEffects.add(ctx);
            ctx.enqueue(new Step.Action("record", Map.of("trigger", ctx.trigger().jsonName())));
          }
        });
    return registry;
  }
}
