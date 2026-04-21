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
 * Adds points to a player's score. Defaults to scoring the acting player; authors can override
 * with an explicit player id (or {@code $variable} reference, which is interpolated).
 *
 * <p>The sentinel {@code "$actingPlayer"} is recognized as "the player who triggered this effect"
 * so authors can omit the parameter without losing clarity in saved JSON.
 */
public final class AddScoreHandler implements CardEffectHandler {

  public static final String ID = "addScore";

  private static final String ACTING_PLAYER_SENTINEL = "$actingPlayer";

  private static final ParamSpec PLAYER = ParamSpec.optional(
      "player", ParamType.TEXT, ACTING_PLAYER_SENTINEL,
      "Player id to score. Use the default to score the acting player.");

  private static final ParamSpec AMOUNT = ParamSpec.required(
      "amount", ParamType.NUMBER, 1,
      "Number of score points to add (may be negative).");

  private static final CardEffectTypeDescriptor DESCRIPTOR = new CardEffectTypeDescriptor(
      ID,
      "Add Score",
      "Adds points to a player's score (defaults to the acting player).",
      Set.of(CardEffectTrigger.ON_PLAY, CardEffectTrigger.ON_DRAW, CardEffectTrigger.ON_DISCARD),
      List.of(PLAYER, AMOUNT));

  @Override
  public CardEffectTypeDescriptor describe() {
    return DESCRIPTOR;
  }

  @Override
  public void apply(CardEffectContext ctx) {
    int amount = ctx.intParam("amount", 0);
    if (amount == 0) {
      return;
    }
    String playerId = resolvePlayerId(ctx);
    if (playerId == null || playerId.isBlank()) {
      return;
    }
    if (!ctx.state().players().containsKey(playerId)) {
      return;
    }
    ctx.state().player(playerId).addScore(amount);
  }

  private static String resolvePlayerId(CardEffectContext ctx) {
    String raw = ctx.stringParam("player", ACTING_PLAYER_SENTINEL);
    if (raw == null || raw.isBlank() || ACTING_PLAYER_SENTINEL.equals(raw.trim())) {
      return ctx.actingPlayerId();
    }
    return ctx.evaluator().interpolate(raw);
  }
}
