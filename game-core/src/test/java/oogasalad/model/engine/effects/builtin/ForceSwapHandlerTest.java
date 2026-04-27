package oogasalad.model.engine.effects.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import oogasalad.model.engine.effects.CardEffectContext;
import oogasalad.model.engine.effects.CardEffectTrigger;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.ZoneState;
import org.junit.jupiter.api.Test;

class ForceSwapHandlerTest {

  private static CardEffectContext context(
      GameState state, ExpressionEvaluator evaluator, String actor, Map<String, Object> params) {
    return new CardEffectContext(
        CardEffectTrigger.ON_PLAY, null, actor, null, null, params,
        state, evaluator, null, null);
  }

  private static ZoneState zoneWith(String id, String... cardIds) {
    ZoneState z = new ZoneState(id);
    for (String cid : cardIds) {
      z.addToTop(new CardInstance(cid, "ct", true));
    }
    return z;
  }

  @Test
  void describe_ForceSwapHandler_IdAndOnPlaySupport() {
    ForceSwapHandler h = new ForceSwapHandler();
    assertEquals("forceSwap", h.describe().id());
    assertTrue(h.describe().supports(CardEffectTrigger.ON_PLAY));
    assertFalse(h.describe().supports(CardEffectTrigger.ON_DRAW));
  }

  @Test
  void apply_BlankActor_NoOp() {
    GameState state = mock(GameState.class);
    new ForceSwapHandler().apply(context(state, mock(ExpressionEvaluator.class), "", Map.of()));
    new ForceSwapHandler().apply(context(state, mock(ExpressionEvaluator.class), null, Map.of()));
  }

  @Test
  void apply_DefaultZone_SwapsHandsBetweenActorAndNextPlayerInTurnOrder() {
    GameState state = mock(GameState.class);
    when(state.turnOrder()).thenReturn(List.of("alice", "bob"));
    ZoneState aliceHand = zoneWith("hand_alice", "a1", "a2");
    ZoneState bobHand = zoneWith("hand_bob", "b1");
    when(state.hasZone("hand_alice")).thenReturn(true);
    when(state.hasZone("hand_bob")).thenReturn(true);
    when(state.zone("hand_alice")).thenReturn(aliceHand);
    when(state.zone("hand_bob")).thenReturn(bobHand);

    new ForceSwapHandler().apply(context(state, mock(ExpressionEvaluator.class), "alice", Map.of()));

    assertEquals(List.of("b1"), aliceHand.cards().stream().map(CardInstance::instanceId).toList());
    assertEquals(List.of("a1", "a2"),
        bobHand.cards().stream().map(CardInstance::instanceId).toList());
  }

  @Test
  void apply_TurnOrderWraps_WrapsBackToFirstPlayer() {
    GameState state = mock(GameState.class);
    when(state.turnOrder()).thenReturn(List.of("alice", "bob"));
    ZoneState aliceHand = zoneWith("hand_alice", "a1");
    ZoneState bobHand = zoneWith("hand_bob", "b1");
    when(state.hasZone("hand_alice")).thenReturn(true);
    when(state.hasZone("hand_bob")).thenReturn(true);
    when(state.zone("hand_alice")).thenReturn(aliceHand);
    when(state.zone("hand_bob")).thenReturn(bobHand);

    new ForceSwapHandler().apply(context(state, mock(ExpressionEvaluator.class), "bob", Map.of()));

    assertEquals(List.of("a1"), bobHand.cards().stream().map(CardInstance::instanceId).toList());
    assertEquals(List.of("b1"), aliceHand.cards().stream().map(CardInstance::instanceId).toList());
  }

  @Test
  void apply_ExplicitWithPlayer_InterpolatesAndSwapsExplicitTarget() {
    GameState state = mock(GameState.class);
    ExpressionEvaluator evaluator = mock(ExpressionEvaluator.class);
    when(evaluator.interpolate("$targetPlayer")).thenReturn("carol");
    ZoneState aliceHand = zoneWith("hand_alice", "a1");
    ZoneState carolHand = zoneWith("hand_carol", "c1", "c2");
    when(state.hasZone("hand_alice")).thenReturn(true);
    when(state.hasZone("hand_carol")).thenReturn(true);
    when(state.zone("hand_alice")).thenReturn(aliceHand);
    when(state.zone("hand_carol")).thenReturn(carolHand);

    new ForceSwapHandler().apply(
        context(state, evaluator, "alice", Map.of("withPlayer", "$targetPlayer")));

    assertEquals(List.of("c1", "c2"),
        aliceHand.cards().stream().map(CardInstance::instanceId).toList());
    assertEquals(List.of("a1"), carolHand.cards().stream().map(CardInstance::instanceId).toList());
  }

  @Test
  void apply_CustomZonePrefix_UsesPrefixedZones() {
    GameState state = mock(GameState.class);
    when(state.turnOrder()).thenReturn(List.of("alice", "bob"));
    ZoneState aliceVault = zoneWith("vault_alice", "a1");
    ZoneState bobVault = zoneWith("vault_bob", "b1");
    when(state.hasZone("vault_alice")).thenReturn(true);
    when(state.hasZone("vault_bob")).thenReturn(true);
    when(state.zone("vault_alice")).thenReturn(aliceVault);
    when(state.zone("vault_bob")).thenReturn(bobVault);

    new ForceSwapHandler()
        .apply(context(state, mock(ExpressionEvaluator.class), "alice", Map.of("zone", "vault")));

    assertEquals(List.of("b1"),
        aliceVault.cards().stream().map(CardInstance::instanceId).toList());
    assertEquals(List.of("a1"), bobVault.cards().stream().map(CardInstance::instanceId).toList());
  }

  @Test
  void apply_CounterpartyEqualsActor_NoSwap() {
    GameState state = mock(GameState.class);
    ExpressionEvaluator evaluator = mock(ExpressionEvaluator.class);
    when(evaluator.interpolate("alice")).thenReturn("alice");
    ZoneState aliceHand = zoneWith("hand_alice", "a1");
    when(state.hasZone("hand_alice")).thenReturn(true);
    when(state.zone("hand_alice")).thenReturn(aliceHand);

    new ForceSwapHandler()
        .apply(context(state, evaluator, "alice", Map.of("withPlayer", "alice")));

    assertEquals(List.of("a1"), aliceHand.cards().stream().map(CardInstance::instanceId).toList());
  }

  @Test
  void apply_TurnOrderTooSmall_NoSwap() {
    GameState state = mock(GameState.class);
    when(state.turnOrder()).thenReturn(List.of("alice"));
    ZoneState aliceHand = zoneWith("hand_alice", "a1");
    when(state.hasZone("hand_alice")).thenReturn(true);
    when(state.zone("hand_alice")).thenReturn(aliceHand);

    new ForceSwapHandler().apply(context(state, mock(ExpressionEvaluator.class), "alice", Map.of()));

    assertEquals(List.of("a1"), aliceHand.cards().stream().map(CardInstance::instanceId).toList());
  }

  @Test
  void apply_ActorMissingFromTurnOrder_NoSwap() {
    GameState state = mock(GameState.class);
    when(state.turnOrder()).thenReturn(List.of("bob", "carol"));
    ZoneState aliceHand = zoneWith("hand_alice", "a1");
    when(state.hasZone("hand_alice")).thenReturn(true);
    when(state.zone("hand_alice")).thenReturn(aliceHand);

    new ForceSwapHandler().apply(context(state, mock(ExpressionEvaluator.class), "alice", Map.of()));

    assertEquals(List.of("a1"), aliceHand.cards().stream().map(CardInstance::instanceId).toList());
  }

  @Test
  void apply_NullTurnOrder_NoSwap() {
    GameState state = mock(GameState.class);
    when(state.turnOrder()).thenReturn(null);
    ZoneState aliceHand = zoneWith("hand_alice", "a1");

    new ForceSwapHandler().apply(context(state, mock(ExpressionEvaluator.class), "alice", Map.of()));

    assertEquals(List.of("a1"), aliceHand.cards().stream().map(CardInstance::instanceId).toList());
  }

  @Test
  void apply_TargetZoneMissing_NoSwap() {
    GameState state = mock(GameState.class);
    when(state.turnOrder()).thenReturn(List.of("alice", "bob"));
    when(state.hasZone("hand_alice")).thenReturn(true);
    when(state.hasZone("hand_bob")).thenReturn(false);
    ZoneState aliceHand = zoneWith("hand_alice", "a1");
    when(state.zone("hand_alice")).thenReturn(aliceHand);

    new ForceSwapHandler().apply(context(state, mock(ExpressionEvaluator.class), "alice", Map.of()));

    assertEquals(List.of("a1"), aliceHand.cards().stream().map(CardInstance::instanceId).toList());
  }

  @Test
  void apply_ActorZoneMissing_NoSwap() {
    GameState state = mock(GameState.class);
    when(state.turnOrder()).thenReturn(List.of("alice", "bob"));
    when(state.hasZone("hand_alice")).thenReturn(false);
    when(state.hasZone("hand_bob")).thenReturn(true);

    new ForceSwapHandler().apply(context(state, mock(ExpressionEvaluator.class), "alice", Map.of()));
  }
}
