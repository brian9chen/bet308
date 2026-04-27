package oogasalad.model.engine.effects.builtin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.PoolDefinition;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.engine.effects.CardEffectContext;
import oogasalad.model.engine.effects.CardEffectTrigger;
import oogasalad.model.engine.effects.CardEffectTypeDescriptor;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.Test;

class AddScoreHandlerTest {

  private static GameState onePlayer() {
    GameDefinition def =
        new GameDefinition(
            Map.of(),
            Map.of(),
            Map.of("z", new ZoneDefinition("z", null, Map.of(), "stack", false)),
            Map.of(),
            new PlayerDefinition(null, "Player", "human", 0),
            Map.of(),
            List.of(),
            Map.of(),
            Map.of(),
            null,
            null,
            Map.of(),
            null,
            Map.of("pot", new PoolDefinition("pot", 0)));
    return new GameState(def, List.of("Alice"), new Random(1));
  }

  @Test
  void describe_includesDrawAndDiscardTriggers() {
    CardEffectTypeDescriptor d = new AddScoreHandler().describe();
    assertEquals(AddScoreHandler.ID, d.id());
    assertTrue(d.supportedTriggers().contains(CardEffectTrigger.ON_DRAW));
    assertTrue(d.supportedTriggers().contains(CardEffectTrigger.ON_DISCARD));
  }

  @Test
  void apply_defaultPlayer_scoresActingPlayer() {
    GameState state = onePlayer();
    assertEquals(0, state.player("Alice").score());
    CardEffectContext ctx =
        new CardEffectContext(
            CardEffectTrigger.ON_PLAY,
            null,
            "Alice",
            null,
            null,
            Map.of("amount", 4),
            state,
            mock(ExpressionEvaluator.class),
            null,
            null);
    new AddScoreHandler().apply(ctx);
    assertEquals(4, state.player("Alice").score());
  }

  @Test
  void apply_zeroAmount_noOp() {
    GameState state = onePlayer();
    CardEffectContext ctx =
        new CardEffectContext(
            CardEffectTrigger.ON_PLAY,
            null,
            "Alice",
            null,
            null,
            Map.of("amount", 0),
            state,
            mock(ExpressionEvaluator.class),
            null,
            null);
    new AddScoreHandler().apply(ctx);
    assertEquals(0, state.player("Alice").score());
  }

  @Test
  void apply_unknownPlayer_noOp() {
    GameState state = onePlayer();
    CardEffectContext ctx =
        new CardEffectContext(
            CardEffectTrigger.ON_PLAY,
            null,
            "Alice",
            null,
            null,
            Map.of("amount", 5, "player", "Nobody"),
            state,
            mock(ExpressionEvaluator.class),
            null,
            null);
    new AddScoreHandler().apply(ctx);
    assertEquals(0, state.player("Alice").score());
  }

  @Test
  void apply_explicitPlayer_resolvesInterpolatedId() {
    GameState state = onePlayer();
    ExpressionEvaluator ev = mock(ExpressionEvaluator.class);
    when(ev.interpolate("Alice")).thenReturn("Alice");
    CardEffectContext ctx =
        new CardEffectContext(
            CardEffectTrigger.ON_PLAY,
            null,
            "Alice",
            null,
            null,
            Map.of("amount", 2, "player", "Alice"),
            state,
            ev,
            null,
            null);
    new AddScoreHandler().apply(ctx);
    assertEquals(2, state.player("Alice").score());
  }
}
