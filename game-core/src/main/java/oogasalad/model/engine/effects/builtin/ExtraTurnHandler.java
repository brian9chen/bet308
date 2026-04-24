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
 * Grants the acting player another turn by setting a flag variable. The turn loop is expected to
 * read and clear this variable, suppressing the usual {@code turnIndex += direction} for one
 * iteration.
 *
 * <p>Default variable name is {@code "extraTurn"}. The turn loop convention is intentionally not
 * implemented inside this handler (SRP): the handler only signals intent; the loop decides how to
 * honor it. Phase B will add the consumption logic to {@code TurnStructureExecutor}.
 */
public final class ExtraTurnHandler implements CardEffectHandler {

  public static final String ID = "extraTurn";

  private static final String DEFAULT_VARIABLE = "extraTurn";

  private static final ParamSpec VARIABLE = ParamSpec.optional(
      "variable", ParamType.VARIABLE_REF, DEFAULT_VARIABLE,
      "Flag variable read by the turn loop to skip advancing turnIndex.");

  private static final CardEffectTypeDescriptor DESCRIPTOR = new CardEffectTypeDescriptor(
      ID,
      "Extra Turn",
      "Grants the acting player another turn after this one.",
      Set.of(CardEffectTrigger.ON_PLAY),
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
