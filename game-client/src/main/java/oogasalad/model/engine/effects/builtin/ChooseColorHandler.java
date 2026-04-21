package oogasalad.model.engine.effects.builtin;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import oogasalad.model.authoring.Step;
import oogasalad.model.engine.effects.CardEffectContext;
import oogasalad.model.engine.effects.CardEffectHandler;
import oogasalad.model.engine.effects.CardEffectTrigger;
import oogasalad.model.engine.effects.CardEffectTypeDescriptor;
import oogasalad.model.engine.effects.ParamSpec;
import oogasalad.model.engine.effects.ParamType;

/**
 * Prompts the acting player to choose a color and stores the result in a runtime variable. Used
 * by UNO's {@code Wild} / {@code WildDrawFour} cards but generic enough for any
 * choose-from-options situation by changing {@code variable} and the prompt label.
 *
 * <p>Implementation strategy: the handler synthesizes an {@code askAction} step and pushes it onto
 * the interpreter's frame stack via {@link CardEffectContext#enqueue(Step)}. This reuses the
 * existing pause/resume machinery in {@code GameflowInterpreter.handleAskAction} rather than
 * duplicating it. In Phase A the enqueuer defaults to a no-op so unit tests don't need a real
 * interpreter; Phase B wires the enqueuer to the live interpreter.
 *
 * <p>If no acting player is set on the context, the handler is a no-op (it cannot ask "nobody" to
 * pick a color).
 */
public final class ChooseColorHandler implements CardEffectHandler {

  public static final String ID = "chooseColor";

  private static final String DEFAULT_VARIABLE = "currentColor";
  private static final String ACK_VARIABLE = "_chooseColorAck";

  private static final ParamSpec VARIABLE = ParamSpec.optional(
      "variable", ParamType.VARIABLE_REF, DEFAULT_VARIABLE,
      "Runtime variable that will receive the chosen color.");

  private static final ParamSpec LABEL = ParamSpec.optional(
      "label", ParamType.TEXT, "Choose a color:",
      "Prompt text shown to the player.");

  private static final CardEffectTypeDescriptor DESCRIPTOR = new CardEffectTypeDescriptor(
      ID,
      "Choose Color",
      "Prompts the acting player to choose a color, stored in the named variable.",
      Set.of(CardEffectTrigger.ON_PLAY),
      List.of(VARIABLE, LABEL));

  @Override
  public CardEffectTypeDescriptor describe() {
    return DESCRIPTOR;
  }

  @Override
  public void apply(CardEffectContext ctx) {
    String actor = ctx.actingPlayerId();
    if (actor == null || actor.isBlank()) {
      return;
    }
    String variable = ctx.stringParam("variable", DEFAULT_VARIABLE);
    String label = ctx.stringParam("label", "Choose a color:");

    Map<String, Object> colorInput = new LinkedHashMap<>();
    colorInput.put("name", variable);
    colorInput.put("type", "color");
    colorInput.put("label", label);

    Map<String, Object> actionInputs = new LinkedHashMap<>();
    actionInputs.put("chooseColor", List.of(colorInput));

    Map<String, Object> params = new LinkedHashMap<>();
    params.put("player", actor);
    params.put("actions", List.of("chooseColor"));
    params.put("actionInputs", actionInputs);
    params.put("variable", ACK_VARIABLE);

    ctx.enqueue(new Step.Action("askAction", params));
  }
}
