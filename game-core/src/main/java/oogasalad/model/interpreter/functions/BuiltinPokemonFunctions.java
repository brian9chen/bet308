package oogasalad.model.interpreter.functions;

import java.util.List;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.ZoneState;
import oogasalad.model.runtime.battle.BattleCardState;
import oogasalad.model.runtime.battle.StatusEffect;
import oogasalad.model.runtime.battle.TypeEffectiveness;

/**
 * Expression functions specific to the Pokémon-style battler engine flavor. Function ids:
 * <ul>
 *   <li>{@code cardHp(cardId)}</li>
 *   <li>{@code cardMaxHp(cardId)}</li>
 *   <li>{@code cardFainted(cardId)}</li>
 *   <li>{@code cardHasStatus(cardId, status)}</li>
 *   <li>{@code activeCardId(zoneId)} — first card-instance-id in {@code zoneId}, or {@code ""}</li>
 *   <li>{@code firstNonFainted(zoneId)} — instance id of first non-fainted card, or {@code ""}</li>
 *   <li>{@code allFainted(zoneId1, zoneId2, ...)} — true when all cards across all listed zones
 *       have HP == 0 (or zones are empty); empty arg list returns false</li>
 *   <li>{@code cardType(cardId)} — first tag of the card template, or {@code ""}</li>
 *   <li>{@code typeMul(moveType, defenderCardId)} — type-effectiveness multiplier</li>
 *   <li>{@code stageMul(cardId, stat)} — stat-stage multiplier (1.0 baseline)</li>
 * </ul>
 *
 * @author Michael Lei
 */
final class BuiltinPokemonFunctions {

  private BuiltinPokemonFunctions() {}

  static List<ExpressionFunction> functions() {
    return List.of(
        function("cardHp", (ctx, args) -> {
          BattleCardState s = lookup(ctx, args.getFirst());
          return s == null ? 0 : s.currentHp();
        }),
        function("cardMaxHp", (ctx, args) -> {
          BattleCardState s = lookup(ctx, args.getFirst());
          return s == null ? 0 : s.maxHp();
        }),
        function("cardFainted", (ctx, args) -> {
          BattleCardState s = lookup(ctx, args.getFirst());
          return s != null && s.isFainted();
        }),
        function("cardHasStatus", (ctx, args) -> {
          BattleCardState s = lookup(ctx, args.get(0));
          if (s == null) {
            return false;
          }
          StatusEffect e = StatusEffect.fromId(ctx.asString(args.get(1))).orElse(null);
          return e != null && s.hasStatus(e);
        }),
        function("activeCardId", (ctx, args) -> {
          String zoneId = ctx.resolveZoneName(args.getFirst());
          if (!ctx.state().hasZone(zoneId)) {
            return "";
          }
          ZoneState zs = ctx.state().zone(zoneId);
          return zs.isEmpty() ? "" : zs.peekTop().instanceId();
        }),
        function("firstNonFainted", (ctx, args) -> {
          String zoneId = ctx.resolveZoneName(args.getFirst());
          if (!ctx.state().hasZone(zoneId)) {
            return "";
          }
          for (CardInstance ci : ctx.state().zone(zoneId).cards()) {
            BattleCardState s = ctx.state().battleRoster().get(ci.instanceId());
            if (s == null || !s.isFainted()) {
              return ci.instanceId();
            }
          }
          return "";
        }),
        function("allFainted", (ctx, args) -> {
          if (args.isEmpty()) {
            return false;
          }
          GameState gs = ctx.state();
          for (Object raw : args) {
            String zoneId = ctx.resolveZoneName(raw);
            if (!gs.hasZone(zoneId)) {
              continue;
            }
            for (CardInstance ci : gs.zone(zoneId).cards()) {
              BattleCardState s = gs.battleRoster().get(ci.instanceId());
              if (s == null || !s.isFainted()) {
                return false;
              }
            }
          }
          return true;
        }),
        function("cardType", (ctx, args) -> {
          String tag = firstTag(ctx.state(), ctx.asString(args.getFirst()));
          return tag == null ? "" : tag;
        }),
        function("typeMul", (ctx, args) -> {
          String moveType = ctx.asString(args.get(0));
          String defenderType = firstTag(ctx.state(), ctx.asString(args.get(1)));
          return TypeEffectiveness.multiplier(moveType, defenderType);
        }),
        function("stageMul", (ctx, args) -> {
          BattleCardState s = lookup(ctx, args.get(0));
          if (s == null) {
            return 1.0;
          }
          int stage = s.statStage(ctx.asString(args.get(1)));
          return stage >= 0 ? (2.0 + stage) / 2.0 : 2.0 / (2.0 - stage);
        }),
        function("moveCount", (ctx, args) -> {
          CardTemplate t = templateOf(ctx.state(), ctx.asString(args.getFirst()));
          return t == null ? 0 : countMoveTags(t);
        }),
        function("moveName", (ctx, args) -> moveField(ctx, args, 0)),
        function("moveType", (ctx, args) -> moveField(ctx, args, 1)),
        function("movePower", (ctx, args) -> {
          String s = moveField(ctx, args, 2);
          if (s == null || s.isBlank()) {
            return 0;
          }
          try {
            return Integer.parseInt(s);
          } catch (NumberFormatException e) {
            return 0;
          }
        }),
        function("moveKind", (ctx, args) -> {
          String s = moveField(ctx, args, 3);
          return s == null || s.isBlank() ? "damage" : s;
        }),
        function("moveStatus", (ctx, args) -> moveField(ctx, args, 4)),
        function("moveChance", (ctx, args) -> {
          String s = moveField(ctx, args, 5);
          if (s == null || s.isBlank()) {
            return 1.0;
          }
          try {
            return Double.parseDouble(s);
          } catch (NumberFormatException e) {
            return 1.0;
          }
        }));
  }

  private static String moveField(ExpressionFunctionContext ctx, List<Object> args, int field) {
    CardTemplate t = templateOf(ctx.state(), ctx.asString(args.get(0)));
    int idx = ctx.asInt(args.get(1));
    if (t == null) {
      return "";
    }
    String tag = nthMoveTag(t, idx);
    if (tag == null) {
      return "";
    }
    String[] parts = tag.split(":", -1);
    int actual = field + 1;
    if (actual >= parts.length) {
      return "";
    }
    return parts[actual];
  }

  private static int countMoveTags(CardTemplate t) {
    if (t.tags() == null) {
      return 0;
    }
    int n = 0;
    for (String tag : t.tags()) {
      if (tag != null && tag.startsWith("move:")) {
        n++;
      }
    }
    return n;
  }

  private static String nthMoveTag(CardTemplate t, int idx) {
    if (t.tags() == null || idx < 0) {
      return null;
    }
    int seen = 0;
    for (String tag : t.tags()) {
      if (tag == null || !tag.startsWith("move:")) {
        continue;
      }
      if (seen == idx) {
        return tag;
      }
      seen++;
    }
    return null;
  }

  private static CardTemplate templateOf(GameState state, String cardIdRaw) {
    if (cardIdRaw == null || cardIdRaw.isBlank()) {
      return null;
    }
    CardTemplate direct = state.getCardTemplate(cardIdRaw);
    if (direct != null) {
      return direct;
    }
    for (ZoneState zs : state.zones().values()) {
      for (CardInstance ci : zs.cards()) {
        if (ci.instanceId().equals(cardIdRaw)) {
          return state.getCardTemplate(ci.cardTypeId());
        }
      }
    }
    return null;
  }

  private static BattleCardState lookup(ExpressionFunctionContext ctx, Object cardIdArg) {
    String raw = ctx.asString(cardIdArg);
    if (raw == null || raw.isBlank()) {
      return null;
    }
    GameState gs = ctx.state();
    BattleCardState direct = gs.battleRoster().get(raw);
    if (direct != null) {
      return direct;
    }
    for (ZoneState zs : gs.zones().values()) {
      for (CardInstance ci : zs.cards()) {
        if (ci.instanceId().equals(raw) || ci.cardTypeId().equals(raw)) {
          return gs.battleRoster().get(ci.instanceId());
        }
      }
    }
    return null;
  }

  private static String firstTag(GameState state, String cardIdRaw) {
    if (cardIdRaw == null || cardIdRaw.isBlank()) {
      return null;
    }
    for (ZoneState zs : state.zones().values()) {
      for (CardInstance ci : zs.cards()) {
        if (ci.instanceId().equals(cardIdRaw) || ci.cardTypeId().equals(cardIdRaw)) {
          CardTemplate t = state.getCardTemplate(ci.cardTypeId());
          if (t != null && t.tags() != null && !t.tags().isEmpty()) {
            return t.tags().getFirst();
          }
          return null;
        }
      }
    }
    return null;
  }

  private static ExpressionFunction function(String id, ExpressionFunctionApplier applier) {
    return new ExpressionFunction() {
      @Override
      public String id() {
        return id;
      }

      @Override
      public Object apply(ExpressionFunctionContext ctx, List<Object> args) {
        return applier.apply(ctx, args);
      }
    };
  }

  @FunctionalInterface
  private interface ExpressionFunctionApplier {
    Object apply(ExpressionFunctionContext ctx, List<Object> args);
  }
}
