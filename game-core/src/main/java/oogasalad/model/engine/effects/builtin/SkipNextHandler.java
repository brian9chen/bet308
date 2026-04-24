package oogasalad.model.engine.effects.builtin;

import java.util.List;
import java.util.Set;
import oogasalad.model.engine.effects.CardEffectContext;
import oogasalad.model.engine.effects.CardEffectHandler;
import oogasalad.model.engine.effects.CardEffectTrigger;
import oogasalad.model.engine.effects.CardEffectTypeDescriptor;
import oogasalad.model.engine.effects.ParamSpec;
import oogasalad.model.engine.effects.ParamType;

/**
 * Causes the next player in turn order to lose their turn. Sets the configured skip variable to
 * {@code true}; the turn loop is expected to consume it (clear and advance turnIndex).
 *
 * <p>Default variable name is {@code "skipNext"}, matching the existing UNO convention used by
 * {@code TurnStructureExecutor.checkAndHandleSkip}.
 */
public final class SkipNextHandler implements CardEffectHandler {

  /** JSON identifier of this effect type. */
  public static final String ID = "skipNext";

  private static final String DEFAULT_VARIABLE = "skipNext";

  private static final ParamSpec VARIABLE = ParamSpec.optional(
      "variable", ParamType.VARIABLE_REF, DEFAULT_VARIABLE,
      "Runtime variable holding the skip flag the turn loop consumes.");

  private static final CardEffectTypeDescriptor DESCRIPTOR = new CardEffectTypeDescriptor(
      ID,
      "Skip Next Player",
      "Causes the next player in turn order to lose their turn.",
      Set.of(CardEffectTrigger.ON_PLAY, CardEffectTrigger.ON_DRAW),
      List.of(VARIABLE));

  @Override
  public CardEffectTypeDescriptor describe() {
    return DESCRIPTOR;
  }

  @Override
  public void apply(CardEffectContext ctx) {
    String variable = ctx.stringParam("variable", DEFAULT_VARIABLE);
    ctx.state().setVariable(variable, true);
  }
}
