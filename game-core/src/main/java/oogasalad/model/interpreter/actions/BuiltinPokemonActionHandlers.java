package oogasalad.model.interpreter.actions;

import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.ZoneState;
import oogasalad.model.runtime.battle.BattleCardState;
import oogasalad.model.runtime.battle.BattleRoster;
import oogasalad.model.runtime.battle.StatusEffect;
import oogasalad.model.runtime.battle.TypeEffectiveness;

/**
 * Authored actions specific to the Pokémon-style battler engine flavor. Registered alongside the
 * generic builtins so the JSON interpreter can dispatch them by id.
 *
 * <p>Action ids:
 * <ul>
 *   <li>{@code initBattleCard} — registers a card's HP in the battle roster</li>
 *   <li>{@code initBattleZone} — initializes every card in a zone using {@code values[0]} as HP</li>
 *   <li>{@code damageCard} — applies typed damage to a target card</li>
 *   <li>{@code healCard} — restores HP on a target card</li>
 *   <li>{@code applyStatus} — adds a status effect to a target card</li>
 *   <li>{@code removeStatus} — removes a status effect from a target card</li>
 *   <li>{@code tickStatus} — applies turn-start status damage and writes a "skipTurn" variable
 *       when the active card is paralyzed and rolls unlucky</li>
 *   <li>{@code adjustStatStage} — changes a stat-stage on a target card</li>
 *   <li>{@code switchActive} — swaps active card with a bench card via zone moves</li>
 * </ul>
 *
 * @author Michael Lei
 */
final class BuiltinPokemonActionHandlers {

  private BuiltinPokemonActionHandlers() {}

  static List<ActionHandler> handlers() {
    return List.of(
        handler("initBattleCard", BuiltinPokemonActionHandlers::initBattleCard),
        handler("initBattleZone", BuiltinPokemonActionHandlers::initBattleZone),
        handler("damageCard", BuiltinPokemonActionHandlers::damageCard),
        handler("healCard", BuiltinPokemonActionHandlers::healCard),
        handler("applyStatus", BuiltinPokemonActionHandlers::applyStatus),
        handler("removeStatus", BuiltinPokemonActionHandlers::removeStatus),
        handler("tickStatus", BuiltinPokemonActionHandlers::tickStatus),
        handler("adjustStatStage", BuiltinPokemonActionHandlers::adjustStatStage),
        handler("switchActive", BuiltinPokemonActionHandlers::switchActive));
  }

  private static void initBattleCard(ActionContext ctx, Map<String, Object> p) {
    String cardId = ctx.resolveString(p.get("cardId"));
    if (cardId == null || cardId.isBlank()) {
      return;
    }
    CardInstance ci = ctx.findCardAcrossZones(cardId);
    if (ci == null) {
      return;
    }
    int maxHp = ctx.resolveInt(p.get("maxHp"), -1);
    if (maxHp <= 0) {
      maxHp = inferMaxHp(ctx.state(), ci);
    }
    if (maxHp <= 0) {
      return;
    }
    ctx.state().battleRoster().register(ci.instanceId(), maxHp);
  }

  private static void initBattleZone(ActionContext ctx, Map<String, Object> p) {
    String zoneId = ctx.resolveString(p.get("zone"));
    if (zoneId == null || !ctx.state().hasZone(zoneId)) {
      return;
    }
    ZoneState zs = ctx.state().zone(zoneId);
    int defaultHp = ctx.resolveInt(p.get("defaultHp"), -1);
    BattleRoster roster = ctx.state().battleRoster();
    for (CardInstance ci : zs.cards()) {
      int hp = inferMaxHp(ctx.state(), ci);
      if (hp <= 0) {
        hp = defaultHp;
      }
      if (hp > 0) {
        roster.register(ci.instanceId(), hp);
      }
    }
  }

  private static void damageCard(ActionContext ctx, Map<String, Object> p) {
    String targetId = ctx.resolveString(p.get("targetCardId"));
    BattleCardState target = lookup(ctx, targetId);
    if (target == null || target.isFainted()) {
      return;
    }
    int basePower = ctx.resolveInt(p.get("power"), 0);
    if (basePower <= 0) {
      return;
    }
    String moveType = ctx.resolveString(p.get("moveType"));
    String attackerCardId = ctx.resolveString(p.get("attackerCardId"));
    String defenderType = cardTypeTag(ctx.state(), targetId);
    String attackerType = cardTypeTag(ctx.state(), attackerCardId);

    double mult = TypeEffectiveness.multiplier(moveType, defenderType);
    double stab = TypeEffectiveness.stab(moveType, attackerType);

    int attackStage = stageOf(ctx, attackerCardId, "atk");
    int defenseStage = target.statStage("def");
    double attackMul = stageMultiplier(attackStage);
    double defenseMul = stageMultiplier(defenseStage);

    boolean burned = attackerCardId != null
        && burnedAttacker(ctx.state(), attackerCardId);
    double burnMul = burned ? 0.5 : 1.0;

    // Damage is the move's base power, modified only by type effectiveness, STAB, stat stages,
    // and burn. HPs in the authored game are tuned to keep matchups multi-turn (see the values
    // in pokemon_battler.json — typical HP 180+ vs typical max damage 60).
    int dealt = (int) Math.max(1.0,
        Math.round(basePower * mult * stab * attackMul / defenseMul * burnMul));
    int actual = target.damage(dealt);

    String effectivenessVar = ctx.resolveString(p.get("effectivenessVar"));
    if (effectivenessVar != null && !effectivenessVar.isBlank()) {
      ctx.state().setVariable(effectivenessVar, mult);
    }
    String dealtVar = ctx.resolveString(p.get("dealtVar"));
    if (dealtVar != null && !dealtVar.isBlank()) {
      ctx.state().setVariable(dealtVar, actual);
    }
  }

  private static void healCard(ActionContext ctx, Map<String, Object> p) {
    String targetId = ctx.resolveString(p.get("targetCardId"));
    BattleCardState target = lookup(ctx, targetId);
    if (target == null) {
      return;
    }
    int amount = ctx.resolveInt(p.get("amount"), 0);
    target.heal(amount);
  }

  private static void applyStatus(ActionContext ctx, Map<String, Object> p) {
    String targetId = ctx.resolveString(p.get("targetCardId"));
    BattleCardState target = lookup(ctx, targetId);
    if (target == null || target.isFainted()) {
      return;
    }
    StatusEffect status = StatusEffect.fromId(ctx.resolveString(p.get("status"))).orElse(null);
    if (status == null) {
      return;
    }
    double chance = ctx.resolveDouble(p.get("chance"), 1.0);
    if (chance < 1.0 && ctx.state().random().nextDouble() >= chance) {
      return;
    }
    target.addStatus(status);
  }

  private static void removeStatus(ActionContext ctx, Map<String, Object> p) {
    String targetId = ctx.resolveString(p.get("targetCardId"));
    BattleCardState target = lookup(ctx, targetId);
    if (target == null) {
      return;
    }
    StatusEffect status = StatusEffect.fromId(ctx.resolveString(p.get("status"))).orElse(null);
    if (status != null) {
      target.removeStatus(status);
    }
  }

  /**
   * Applies start-of-turn status effects to {@code targetCardId} (poison and burn deal 1/8 max HP)
   * and, when the card is paralyzed, sets the variable named in {@code skipVar} to {@code true}
   * with 25% probability.
   */
  private static void tickStatus(ActionContext ctx, Map<String, Object> p) {
    String targetId = ctx.resolveString(p.get("targetCardId"));
    BattleCardState target = lookup(ctx, targetId);
    if (target == null || target.isFainted()) {
      return;
    }
    if (target.hasStatus(StatusEffect.POISON)) {
      target.damage(Math.max(1, target.maxHp() / 8));
    }
    if (target.hasStatus(StatusEffect.BURN)) {
      target.damage(Math.max(1, target.maxHp() / 8));
    }
    String skipVar = ctx.resolveString(p.get("skipVar"));
    if (target.hasStatus(StatusEffect.PARALYZE)
        && skipVar != null && !skipVar.isBlank()) {
      boolean skip = ctx.state().random().nextDouble() < 0.25;
      ctx.state().setVariable(skipVar, skip);
    } else if (skipVar != null && !skipVar.isBlank()) {
      ctx.state().setVariable(skipVar, false);
    }
  }

  private static void adjustStatStage(ActionContext ctx, Map<String, Object> p) {
    String targetId = ctx.resolveString(p.get("targetCardId"));
    BattleCardState target = lookup(ctx, targetId);
    if (target == null || target.isFainted()) {
      return;
    }
    String stat = ctx.resolveString(p.get("stat"));
    int delta = ctx.resolveInt(p.get("delta"), 0);
    if (stat != null && !stat.isBlank() && delta != 0) {
      target.adjustStatStage(stat, delta);
    }
  }

  /**
   * Moves the card identified by {@code cardId} from {@code benchZone} into the (assumed empty)
   * {@code activeZone}, sending whatever was in active back to the bench. No-op when either zone
   * is missing or the bench card is not present. Active stat stages are reset on switch.
   */
  private static void switchActive(ActionContext ctx, Map<String, Object> p) {
    String activeZone = ctx.resolveString(p.get("activeZone"));
    String benchZone = ctx.resolveString(p.get("benchZone"));
    String cardId = ctx.resolveString(p.get("cardId"));
    GameState s = ctx.state();
    if (activeZone == null || benchZone == null
        || !s.hasZone(activeZone) || !s.hasZone(benchZone)) {
      return;
    }
    ZoneState active = s.zone(activeZone);
    ZoneState bench = s.zone(benchZone);

    CardInstance incoming = null;
    for (CardInstance ci : bench.cards()) {
      if (ci.instanceId().equals(cardId) || ci.cardTypeId().equals(cardId)) {
        incoming = ci;
        break;
      }
    }
    if (incoming == null) {
      return;
    }
    bench.remove(incoming);

    if (!active.isEmpty()) {
      CardInstance outgoing = active.drawFromTop();
      BattleCardState bcs = s.battleRoster().get(outgoing.instanceId());
      if (bcs != null) {
        bcs.clearStatStages();
      }
      bench.addToTop(outgoing);
    }
    incoming.setFaceUp(true);
    active.addToTop(incoming);
  }

  // ── helpers ────────────────────────────────────────────────────────────────

  private static BattleCardState lookup(ActionContext ctx, String cardIdRaw) {
    if (cardIdRaw == null || cardIdRaw.isBlank()) {
      return null;
    }
    CardInstance ci = ctx.findCardAcrossZones(cardIdRaw);
    String instId = ci != null ? ci.instanceId() : cardIdRaw;
    return ctx.state().battleRoster().get(instId);
  }

  private static int inferMaxHp(GameState state, CardInstance ci) {
    CardTemplate t = state.getCardTemplate(ci.cardTypeId());
    if (t == null || t.values() == null || t.values().isEmpty()) {
      return -1;
    }
    Integer first = t.values().getFirst();
    return first == null ? -1 : first;
  }

  private static String cardTypeTag(GameState state, String cardIdRaw) {
    if (cardIdRaw == null) {
      return null;
    }
    CardInstance ci = null;
    for (ZoneState zs : state.zones().values()) {
      for (CardInstance c : zs.cards()) {
        if (c.instanceId().equals(cardIdRaw) || c.cardTypeId().equals(cardIdRaw)) {
          ci = c;
          break;
        }
      }
      if (ci != null) {
        break;
      }
    }
    if (ci == null) {
      return null;
    }
    CardTemplate t = state.getCardTemplate(ci.cardTypeId());
    if (t == null || t.tags() == null || t.tags().isEmpty()) {
      return null;
    }
    return t.tags().getFirst();
  }

  private static int stageOf(ActionContext ctx, String cardIdRaw, String stat) {
    BattleCardState bcs = lookup(ctx, cardIdRaw);
    return bcs == null ? 0 : bcs.statStage(stat);
  }

  private static double stageMultiplier(int stage) {
    if (stage >= 0) {
      return (2.0 + stage) / 2.0;
    }
    return 2.0 / (2.0 - stage);
  }

  private static boolean burnedAttacker(GameState state, String cardIdRaw) {
    CardInstance ci = null;
    for (ZoneState zs : state.zones().values()) {
      for (CardInstance c : zs.cards()) {
        if (c.instanceId().equals(cardIdRaw) || c.cardTypeId().equals(cardIdRaw)) {
          ci = c;
          break;
        }
      }
      if (ci != null) {
        break;
      }
    }
    if (ci == null) {
      return false;
    }
    BattleCardState bcs = state.battleRoster().get(ci.instanceId());
    return bcs != null && bcs.hasStatus(StatusEffect.BURN);
  }

  private static ActionHandler handler(String id, ActionApplier applier) {
    return new ActionHandler() {
      @Override
      public String id() {
        return id;
      }

      @Override
      public void execute(ActionContext ctx, Map<String, Object> params) {
        applier.execute(ctx, params == null ? Map.of() : params);
      }
    };
  }

  @FunctionalInterface
  private interface ActionApplier {
    void execute(ActionContext ctx, Map<String, Object> params);
  }
}
