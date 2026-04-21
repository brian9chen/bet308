package oogasalad.model.engine.effects.builtin;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import oogasalad.model.engine.effects.CardEffectContext;
import oogasalad.model.engine.effects.CardEffectHandler;
import oogasalad.model.engine.effects.CardEffectTrigger;
import oogasalad.model.engine.effects.CardEffectTypeDescriptor;
import oogasalad.model.engine.effects.ParamSpec;
import oogasalad.model.engine.effects.ParamType;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.ZoneState;

/**
 * Swaps the contents of two players' per-player zones (e.g. their hands). Useful for "swap hand"
 * cards in shedding-style games ({@code onPlay}).
 *
 * <p>Zone resolution: this handler operates on per-player zones whose runtime ids follow the
 * {@code <prefix>_<playerId>} convention used throughout the engine (see
 * {@link GameState} initialization). Pass the prefix via the {@code zone} parameter
 * (default {@code "hand"}).
 *
 * <p>Counter-party resolution: if {@code withPlayer} is omitted/blank, defaults to the next player
 * in {@link GameState#turnOrder()}. String values are interpolated so authors can pass
 * {@code "$targetPlayer"} from a prior step.
 *
 * <p>The swap is a no-op when the resolved counter-party equals the actor or when either zone
 * does not exist.
 */
public final class ForceSwapHandler implements CardEffectHandler {

  public static final String ID = "forceSwap";

  private static final String DEFAULT_ZONE_PREFIX = "hand";

  private static final ParamSpec WITH_PLAYER = ParamSpec.optional(
      "withPlayer", ParamType.TEXT, "",
      "Counter-party player id (or $variable). Empty selects the next player in turn order.");

  private static final ParamSpec ZONE = ParamSpec.optional(
      "zone", ParamType.ZONE_REF, DEFAULT_ZONE_PREFIX,
      "Zone prefix to swap. Combined with player id as <prefix>_<playerId>.");

  private static final CardEffectTypeDescriptor DESCRIPTOR = new CardEffectTypeDescriptor(
      ID,
      "Force Hand Swap",
      "Swaps the contents of two players' per-player zones (e.g. their hands).",
      Set.of(CardEffectTrigger.ON_PLAY),
      List.of(WITH_PLAYER, ZONE));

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
    String zonePrefix = ctx.stringParam("zone", DEFAULT_ZONE_PREFIX);
    String other = resolveCounterparty(ctx, actor);
    if (other == null || other.equals(actor)) {
      return;
    }
    String myZoneId = zonePrefix + "_" + actor;
    String otherZoneId = zonePrefix + "_" + other;
    GameState state = ctx.state();
    if (!state.hasZone(myZoneId) || !state.hasZone(otherZoneId)) {
      return;
    }
    swap(state.zone(myZoneId), state.zone(otherZoneId));
  }

  private static String resolveCounterparty(CardEffectContext ctx, String actor) {
    String raw = ctx.stringParam("withPlayer", "");
    if (raw == null || raw.isBlank()) {
      return nextPlayerInOrder(ctx, actor);
    }
    return ctx.evaluator().interpolate(raw);
  }

  private static String nextPlayerInOrder(CardEffectContext ctx, String actor) {
    List<String> order = ctx.state().turnOrder();
    if (order == null || order.size() < 2) {
      return null;
    }
    int idx = order.indexOf(actor);
    if (idx < 0) {
      return null;
    }
    return order.get((idx + 1) % order.size());
  }

  private static void swap(ZoneState a, ZoneState b) {
    List<CardInstance> aCards = new ArrayList<>(a.cards());
    List<CardInstance> bCards = new ArrayList<>(b.cards());
    a.clear();
    b.clear();
    for (CardInstance c : bCards) {
      a.addToTop(c);
    }
    for (CardInstance c : aCards) {
      b.addToTop(c);
    }
  }
}
