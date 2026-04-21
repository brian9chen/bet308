package oogasalad.model.interpreter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import oogasalad.model.authoring.CardEffect;
import oogasalad.model.authoring.CardEffect.EffectDescriptor;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.Step;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.authoring.ZoneDefinition.EffectRole;
import oogasalad.model.engine.effects.CardEffectContext;
import oogasalad.model.engine.effects.CardEffectEngine;
import oogasalad.model.engine.effects.CardEffectHandler;
import oogasalad.model.engine.effects.CardEffectRegistry;
import oogasalad.model.engine.effects.CardEffectTrigger;
import oogasalad.model.engine.effects.CardEffectTypeDescriptor;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * End-to-end exercise of the card effect plumbing wired through {@link ActionExecutor}. Focuses on
 * the integration seam rather than individual handlers (those are covered by their own tests):
 * resolveCardEffects, the {@code triggerEffect} action, and auto-firing for {@code
 * ZoneDefinition.EffectRole}.
 *
 * <p>Each test uses a small {@link RecordingHandler} so assertions can target trigger + card
 * invariants directly rather than piggybacking on a built-in's side effects.
 */
class ActionExecutorCardEffectTest {

  private static final String RECORD_TYPE = "testRecord";
  private static final String SKIP_TYPE = "skipCard";
  private static final String SKIP_RANK = "Skip";
  private static final String PLAIN_TYPE = "plainCard";
  private static final String PLAIN_RANK = "Plain";

  private RecordingHandler recorder;
  private GameState state;
  private ActionExecutor executor;

  @BeforeEach
  void setUp() {
    recorder = new RecordingHandler();
    CardEffectRegistry registry = CardEffectRegistry.withBuiltins();
    registry.register(recorder);
    CardEffectEngine engine = new CardEffectEngine(registry);

    Map<String, CardTemplate> cardTypes = new LinkedHashMap<>();
    cardTypes.put(SKIP_TYPE,
        new CardTemplate(SKIP_TYPE, "Skip", "red", SKIP_RANK, "red", List.of(), List.of(), "", ""));
    cardTypes.put(PLAIN_TYPE,
        new CardTemplate(PLAIN_TYPE, "Plain", "red", PLAIN_RANK, "red", List.of(), List.of(),
            "", ""));

    Map<String, ZoneDefinition> zones = new LinkedHashMap<>();
    zones.put("hand",
        new ZoneDefinition("hand", null, Map.of(), "stack", true, EffectRole.HAND));
    zones.put("playArea",
        new ZoneDefinition("playArea", null, Map.of(), "stack", false, EffectRole.PLAY));
    zones.put("discardPile",
        new ZoneDefinition("discardPile", null, Map.of(), "stack", false, EffectRole.DISCARD));
    zones.put("drawPile",
        new ZoneDefinition("drawPile", null, Map.of(), "stack", false, EffectRole.NONE));
    zones.put("quietZone",
        new ZoneDefinition("quietZone", null, Map.of(), "stack", false));

    // Effects fire the recorder for every trigger (blank declared trigger matches all).
    Map<String, CardEffect> cardEffects = new LinkedHashMap<>();
    cardEffects.put(SKIP_RANK,
        new CardEffect(null, List.of(new EffectDescriptor(RECORD_TYPE, Map.of()))));
    // Plain has no effect declaration — used to verify silent no-op paths.

    GameDefinition def = new GameDefinition(
        cardTypes,
        Map.of(),
        zones,
        Map.of(),
        new PlayerDefinition(null, "Player", "human", 0),
        new LinkedHashMap<>(),
        List.of(),
        Map.of(),
        cardEffects,
        null,
        null,
        Map.of(),
        null,
        Map.of());

    state = new GameState(def, List.of("Alice"), new Random(0));
    state.setActivePlayerId("Alice");
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);
    executor = new ActionExecutor(state, evaluator, engine, step -> {});
  }

  @Test
  void resolveCardEffects_firesOnPlayForTopCard() {
    CardInstance skip = placeIn("quietZone", SKIP_TYPE);

    executor.resolveCardEffects("quietZone");

    assertEquals(List.of(CardEffectTrigger.ON_PLAY), recorder.triggers);
    assertEquals(List.of(skip.instanceId()), recorder.cardInstanceIds);
  }

  @Test
  void resolveCardEffects_emptyZone_doesNotFire() {
    executor.resolveCardEffects("quietZone");

    assertTrue(recorder.triggers.isEmpty());
  }

  @Test
  void resolveCardEffects_cardWithNoEffectDeclaration_doesNotFire() {
    placeIn("quietZone", PLAIN_TYPE);

    executor.resolveCardEffects("quietZone");

    assertTrue(recorder.triggers.isEmpty());
  }

  @Test
  void triggerEffect_withZone_firesTopCardWithRequestedTrigger() {
    placeIn("quietZone", SKIP_TYPE);

    executor.execute(new Step.Action("triggerEffect",
        Map.of("zone", "quietZone", "trigger", "onDiscard")));

    assertEquals(List.of(CardEffectTrigger.ON_DISCARD), recorder.triggers);
  }

  @Test
  void triggerEffect_defaultsToOnPlayWhenTriggerOmitted() {
    placeIn("quietZone", SKIP_TYPE);

    executor.execute(new Step.Action("triggerEffect", Map.of("zone", "quietZone")));

    assertEquals(List.of(CardEffectTrigger.ON_PLAY), recorder.triggers);
  }

  @Test
  void triggerEffect_withRank_firesWithoutCardInstance() {
    executor.execute(new Step.Action("triggerEffect",
        Map.of("rank", SKIP_RANK, "trigger", "onDraw")));

    assertEquals(List.of(CardEffectTrigger.ON_DRAW), recorder.triggers);
    assertEquals(1, recorder.cardInstanceIds.size());
    assertNull(recorder.cardInstanceIds.get(0),
        "rank-based dispatch should not attach a card instance");
  }

  @Test
  void triggerEffect_unknownTriggerString_fallsBackToOnPlay() {
    placeIn("quietZone", SKIP_TYPE);

    executor.execute(new Step.Action("triggerEffect",
        Map.of("zone", "quietZone", "trigger", "onSomethingWeird")));

    assertEquals(List.of(CardEffectTrigger.ON_PLAY), recorder.triggers);
  }

  @Test
  void executeMove_intoPlayRoleZone_autoFiresOnPlay() {
    CardInstance skip = placeIn("quietZone", SKIP_TYPE);

    executor.execute(new Step.Action("move",
        Map.of("from", "quietZone", "to", "playArea", "cardId", skip.instanceId())));

    assertEquals(List.of(CardEffectTrigger.ON_PLAY), recorder.triggers);
    assertEquals(List.of(skip.instanceId()), recorder.cardInstanceIds);
  }

  @Test
  void executeMove_intoDiscardRoleZone_autoFiresOnDiscard() {
    CardInstance skip = placeIn("quietZone", SKIP_TYPE);

    executor.execute(new Step.Action("move",
        Map.of("from", "quietZone", "to", "discardPile", "cardId", skip.instanceId())));

    assertEquals(List.of(CardEffectTrigger.ON_DISCARD), recorder.triggers);
    assertEquals(List.of(skip.instanceId()), recorder.cardInstanceIds);
  }

  @Test
  void executeMove_intoNoneRoleZone_doesNotAutoFire() {
    CardInstance skip = placeIn("drawPile", SKIP_TYPE);

    executor.execute(new Step.Action("move",
        Map.of("from", "drawPile", "to", "quietZone", "cardId", skip.instanceId())));

    assertTrue(recorder.triggers.isEmpty());
  }

  @Test
  void executeDeal_intoPerPlayerHandRoleZone_firesOnDrawForEachCard() {
    placeIn("drawPile", SKIP_TYPE);
    placeIn("drawPile", SKIP_TYPE);
    placeIn("drawPile", PLAIN_TYPE); // no effect declared, silently skipped

    executor.execute(new Step.Action("deal",
        Map.of("from", "drawPile", "to", "hand_Alice", "amount", 3, "face", "up")));

    assertEquals(
        List.of(CardEffectTrigger.ON_DRAW, CardEffectTrigger.ON_DRAW),
        recorder.triggers,
        "only Skip cards have effects; Plain silently skipped");
  }

  @Test
  void executeDeal_intoNoneRoleZone_doesNotAutoFire() {
    placeIn("drawPile", SKIP_TYPE);

    executor.execute(new Step.Action("deal",
        Map.of("from", "drawPile", "to", "quietZone", "amount", 1, "face", "up")));

    assertTrue(recorder.triggers.isEmpty());
  }

  private CardInstance placeIn(String zoneId, String cardTypeId) {
    CardInstance ci = state.createCardInstance(cardTypeId, true);
    state.zone(zoneId).addToTop(ci);
    return ci;
  }

  // ── Test handler ───────────────────────────────────────────────────────────

  private static final class RecordingHandler implements CardEffectHandler {

    final List<CardEffectTrigger> triggers = new ArrayList<>();
    final List<String> cardInstanceIds = new ArrayList<>();

    private static final CardEffectTypeDescriptor DESCRIPTOR = new CardEffectTypeDescriptor(
        RECORD_TYPE,
        "Test Record",
        "Records every invocation for test assertions.",
        Set.of(CardEffectTrigger.ON_PLAY, CardEffectTrigger.ON_DRAW, CardEffectTrigger.ON_DISCARD),
        List.of());

    @Override
    public CardEffectTypeDescriptor describe() {
      return DESCRIPTOR;
    }

    @Override
    public void apply(CardEffectContext ctx) {
      assertNotNull(ctx, "context");
      triggers.add(ctx.trigger());
      cardInstanceIds.add(ctx.card() == null ? null : ctx.card().instanceId());
    }
  }
}
