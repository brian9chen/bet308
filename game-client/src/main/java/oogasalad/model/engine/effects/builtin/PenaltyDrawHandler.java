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
 * Adds a pending draw penalty (e.g. UNO's {@code DrawTwo} / {@code WildDrawFour}). The penalty is
 * stored in a runtime variable; the turn loop is expected to consume it on the next player's turn
 * by dealing the configured number of cards and resetting the variable to zero.
 *
 * <p>Stacking semantics: each application <em>adds</em> to the current penalty rather than
 * overwriting, so authors can model house rules like "DrawTwo can be stacked on DrawTwo" simply by
 * letting the same handler fire again.
 */
public final class PenaltyDrawHandler implements CardEffectHandler {

  public static final String ID = "penaltyDraw";

  private static final String DEFAULT_VARIABLE = "drawPenalty";

  private static final ParamSpec AMOUNT = ParamSpec.required(
      "amount", ParamType.NUMBER, 2,
      "Number of cards the next player must draw.");

  private static final ParamSpec VARIABLE = ParamSpec.optional(
      "variable", ParamType.VARIABLE_REF, DEFAULT_VARIABLE,
      "Runtime variable accumulating the pending draw penalty.");

  private static final CardEffectTypeDescriptor DESCRIPTOR = new CardEffectTypeDescriptor(
      ID,
      "Force Penalty Draw",
      "Forces the next player to draw N cards before playing.",
      Set.of(CardEffectTrigger.ON_PLAY, CardEffectTrigger.ON_DRAW),
      List.of(AMOUNT, VARIABLE));

  @Override
  public CardEffectTypeDescriptor describe() {
    return DESCRIPTOR;
  }

  @Override
  public void apply(CardEffectContext ctx) {
    int amount = ctx.intParam("amount", 2);
    if (amount <= 0) {
      return;
    }
    String variable = ctx.stringParam("variable", DEFAULT_VARIABLE);
    Object current = ctx.state().getVariable(variable);
    int existing = current instanceof Number n ? n.intValue() : 0;
    ctx.state().setVariable(variable, existing + amount);
  }
}
