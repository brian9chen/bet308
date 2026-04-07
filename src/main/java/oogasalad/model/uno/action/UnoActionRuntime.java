package oogasalad.model.uno.action;

import java.util.Objects;
import oogasalad.model.uno.config.ActionDef;
import oogasalad.model.uno.config.UNOConfig;

/**
 * Builds runtime {@link UnoAction} instances from {@link UNOConfig} / {@link ActionDef} (including
 * JSON-loaded definitions).
 */
public final class UnoActionRuntime {

  private UnoActionRuntime() {}

  /**
   * Resolves the declarative rule for playing a card: first {@code PLAY_CARD} entry in config, or a
   * built-in default equivalent to classic UNO matching plus empty discard and wild-top allowances.
   */
  public static UnoAction resolvePlayCard(UNOConfig config) {
    Objects.requireNonNull(config, "config");
    return config.actions().stream()
        .filter(a -> a != null && "PLAY_CARD".equalsIgnoreCase(a.id()))
        .findFirst()
        .map(UnoActionRuntime::fromActionDef)
        .orElseGet(UnoActionRuntime::defaultPlayCard);
  }

  static UnoAction fromActionDef(ActionDef def) {
    Objects.requireNonNull(def, "def");
    Objects.requireNonNull(def.id(), "id");
    Condition match =
        def.match() == null
            ? MatchCardCondition.classicUno().asCondition()
            : def.match().toMatchCardCondition().asCondition();
    Condition condition = wrapStandardPlayCardGuards(match);
    UnoActionEffect effect =
        UnoActionEffectIds.resolveForActionId(def.id(), def.effect());
    return new UnoAction(def.id(), condition, effect);
  }

  static UnoAction defaultPlayCard() {
    Condition match = MatchCardCondition.classicUno().asCondition();
    return new UnoAction(
        "PLAY_CARD", wrapStandardPlayCardGuards(match), CardPlayEffect.INSTANCE);
  }

  /**
   * Classic UNO table rules layered on the declarative match: opening an empty discard, and playing
   * any card on a wild-colored top discard.
   */
  static Condition wrapStandardPlayCardGuards(Condition declarativeMatch) {
    Objects.requireNonNull(declarativeMatch, "declarativeMatch");
    return ctx -> {
      if (ctx.topDiscard().isEmpty()) {
        return true;
      }
      if ("wild".equalsIgnoreCase(ctx.topDiscard().get().color())) {
        return true;
      }
      return declarativeMatch.evaluate(ctx);
    };
  }
}