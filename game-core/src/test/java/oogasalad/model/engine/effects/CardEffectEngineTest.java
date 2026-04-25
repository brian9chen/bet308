package oogasalad.model.engine.effects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import oogasalad.model.authoring.CardEffect;
import oogasalad.model.authoring.CardEffect.EffectDescriptor;
import oogasalad.model.engine.effects.CardEffectEngine.EffectContextBuilder;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CardEffectEngineTest {

  /** Records the order in which apply() is called and which params it received. */
  private static final class RecordingHandler implements CardEffectHandler {
    private final String id;
    private final Set<CardEffectTrigger> supported;
    final List<Map<String, Object>> applied = new ArrayList<>();

    RecordingHandler(String id, Set<CardEffectTrigger> supported) {
      this.id = id;
      this.supported = supported;
    }

    @Override
    public CardEffectTypeDescriptor describe() {
      return new CardEffectTypeDescriptor(id, id, "recording", supported, List.of());
    }

    @Override
    public void apply(CardEffectContext ctx) {
      applied.add(Map.copyOf(ctx.effectParams()));
    }
  }

  private CardEffectRegistry registry;
  private RecordingHandler alpha;
  private RecordingHandler beta;
  private CardEffectEngine engine;
  private GameState mockState;
  private ExpressionEvaluator mockEvaluator;

  @BeforeEach
  void setUp() {
    registry = new CardEffectRegistry();
    alpha = new RecordingHandler("alpha",
        Set.of(CardEffectTrigger.ON_PLAY, CardEffectTrigger.ON_DRAW));
    beta = new RecordingHandler("beta", Set.of(CardEffectTrigger.ON_PLAY));
    registry.register(alpha);
    registry.register(beta);
    engine = new CardEffectEngine(registry);
    mockState = mock(GameState.class);
    mockEvaluator = mock(ExpressionEvaluator.class);
  }

  private EffectContextBuilder builder() {
    return (trigger, params) -> new CardEffectContext(
        trigger, null, "p1", null, null, params,
        mockState, mockEvaluator, null, null);
  }

  @Test
  void fire_TwoOnPlayHandlers_AppliesInOrderWithParams() {
    CardEffect ce = new CardEffect("onPlay", List.of(
        new EffectDescriptor("alpha", Map.of("k", 1)),
        new EffectDescriptor("beta", Map.of("k", 2))));

    engine.fire(ce, CardEffectTrigger.ON_PLAY, builder());

    assertEquals(1, alpha.applied.size());
    assertEquals(1, beta.applied.size());
    assertEquals(1, alpha.applied.getFirst().get("k"));
    assertEquals(2, beta.applied.getFirst().get("k"));
  }

  @Test
  void fire_MismatchedDeclaresOnPlayFiresOnDraw_NoopOnHandlers() {
    CardEffect ce = new CardEffect("onPlay", List.of(
        new EffectDescriptor("alpha", Map.of())));

    engine.fire(ce, CardEffectTrigger.ON_DRAW, builder());

    assertTrue(alpha.applied.isEmpty());
  }

  @Test
  void fire_BlankCardEffectDeclares_FiresOnAnyTrigger() {
    CardEffect ce = new CardEffect(null, List.of(
        new EffectDescriptor("alpha", Map.of())));

    engine.fire(ce, CardEffectTrigger.ON_DRAW, builder());

    assertEquals(1, alpha.applied.size());
  }

  @Test
  void fire_UnregisteredTypeId_ThrowsWithGhostId() {
    CardEffect ce = new CardEffect("onPlay", List.of(
        new EffectDescriptor("ghost", Map.of())));

    IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
        () -> engine.fire(ce, CardEffectTrigger.ON_PLAY, builder()));
    assertTrue(ex.getMessage().contains("ghost"));
  }

  @Test
  void fire_HandlerMissingTrigger_ThrowsNotSupported() {
    // beta only supports ON_PLAY; declaring onDraw should be rejected at dispatch time.
    CardEffect ce = new CardEffect("onDraw", List.of(
        new EffectDescriptor("beta", Map.of())));

    IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
        () -> engine.fire(ce, CardEffectTrigger.ON_DRAW, builder()));
    assertTrue(ex.getMessage().contains("does not support"));
  }

  @Test
  void fire_NullCardEffect_NoopOnHandlers() {
    engine.fire(null, CardEffectTrigger.ON_PLAY, builder());
    assertTrue(alpha.applied.isEmpty());
    assertTrue(beta.applied.isEmpty());
  }

  @Test
  void fire_EmptyEffectList_NoopOnHandlers() {
    CardEffect ce = new CardEffect("onPlay", List.of());
    engine.fire(ce, CardEffectTrigger.ON_PLAY, builder());
    assertTrue(alpha.applied.isEmpty());
  }

  @Test
  void fireForRank_MapByRank_InvokesForMatchingKeyOnly() {
    CardEffect ce = new CardEffect("onPlay", List.of(
        new EffectDescriptor("alpha", Map.of())));
    Map<String, CardEffect> byRank = Map.of("Skip", ce);

    engine.fireForRank(byRank, "Skip", CardEffectTrigger.ON_PLAY, builder());
    engine.fireForRank(byRank, "Reverse", CardEffectTrigger.ON_PLAY, builder());

    assertEquals(1, alpha.applied.size());
  }

  @Test
  void fireForRank_NullMapOrNullRank_Noop() {
    engine.fireForRank(null, "Skip", CardEffectTrigger.ON_PLAY, builder());
    engine.fireForRank(Map.of(), null, CardEffectTrigger.ON_PLAY, builder());
    assertTrue(alpha.applied.isEmpty());
  }
}
