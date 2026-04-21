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
 * Flips the sign of the direction variable so the turn loop reverses player order. Default
 * variable name is {@code "direction"}, matching the existing UNO convention.
 *
 * <p>If the current value is missing or non-numeric, the variable is initialized to {@code -1}
 * (i.e. treated as if the prior direction was {@code +1}).
 */
public final class ReverseDirectionHandler implements CardEffectHandler {

  public static final String ID = "reverseDirection";

  private static final String DEFAULT_VARIABLE = "direction";

  private static final ParamSpec VARIABLE = ParamSpec.optional(
      "variable", ParamType.VARIABLE_REF, DEFAULT_VARIABLE,
      "Runtime variable holding the direction (+1 forward, -1 reverse).");

  private static final CardEffectTypeDescriptor DESCRIPTOR = new CardEffectTypeDescriptor(
      ID,
      "Reverse Direction",
      "Flips the turn order direction (+1 ↔ −1).",
      Set.of(CardEffectTrigger.ON_PLAY, CardEffectTrigger.ON_DRAW),
      List.of(VARIABLE));

  @Override
  public CardEffectTypeDescriptor describe() {
    return DESCRIPTOR;
  }

  @Override
  public void apply(CardEffectContext ctx) {
    String variable = ctx.stringParam("variable", DEFAULT_VARIABLE);
    Object current = ctx.state().getVariable(variable);
    int direction = current instanceof Number n ? n.intValue() : 1;
    ctx.state().setVariable(variable, -direction);
  }
}
