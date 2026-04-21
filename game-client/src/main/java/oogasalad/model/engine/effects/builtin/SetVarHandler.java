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
 * Sets a runtime variable to a literal value or interpolated string. Mirrors the semantics of the
 * {@code setVar} action in {@code ActionExecutor}: numbers and booleans are stored as-is; string
 * values pass through {@link oogasalad.model.interpreter.ExpressionEvaluator#interpolate}, so
 * authors can substitute {@code $variableName} references.
 *
 * <p>Supported on every trigger so authors can use it as a generic side-effect hook (e.g.
 * "increment a counter on each draw").
 */
public final class SetVarHandler implements CardEffectHandler {

  public static final String ID = "setVar";

  private static final ParamSpec VARIABLE = ParamSpec.required(
      "variable", ParamType.VARIABLE_REF, "",
      "Runtime variable to set.");

  private static final ParamSpec VALUE = ParamSpec.required(
      "value", ParamType.EXPRESSION, "",
      "Value to assign. Strings are interpolated ($var substitutions); other types stored as-is.");

  private static final CardEffectTypeDescriptor DESCRIPTOR = new CardEffectTypeDescriptor(
      ID,
      "Set Variable",
      "Sets a runtime variable to the given value (with $variable interpolation for strings).",
      Set.of(CardEffectTrigger.ON_PLAY, CardEffectTrigger.ON_DRAW, CardEffectTrigger.ON_DISCARD),
      List.of(VARIABLE, VALUE));

  @Override
  public CardEffectTypeDescriptor describe() {
    return DESCRIPTOR;
  }

  @Override
  public void apply(CardEffectContext ctx) {
    String variable = ctx.stringParam("variable", "");
    if (variable.isBlank()) {
      return;
    }
    Object value = ctx.param("value");
    if (value instanceof String s) {
      value = ctx.evaluator().interpolate(s);
    }
    ctx.state().setVariable(variable, value);
  }
}
