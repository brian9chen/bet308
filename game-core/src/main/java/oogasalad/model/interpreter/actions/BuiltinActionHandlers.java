package oogasalad.model.interpreter.actions;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.DeckDefinition;
import oogasalad.model.authoring.TurnStructure;
import oogasalad.model.engine.effects.CardEffectTrigger;
import oogasalad.model.interpreter.TurnStructureExecutor;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.PlayerState;
import oogasalad.model.runtime.ZoneState;

/**
 * Built-in authored actions registered by the standard runtime.
 *
 * @author Allen Yao
 */
final class BuiltinActionHandlers {

  private static final int DEFAULT_REMOVE_GROUP_SIZE = 4;
  private static final int TURN_EFFECT_CONSUMPTION_SAFETY_ITERATIONS = 64;

  private static final List<ActionHandler> STANDARD_HANDLERS = List.of(
      handler("deal", BuiltinActionHandlers::deal),
      handler("move", BuiltinActionHandlers::move),
      handler("moveMatching", BuiltinActionHandlers::moveMatching),
      handler("drawRandom", BuiltinActionHandlers::drawRandom),
      handler("flip", BuiltinActionHandlers::flip),
      handler("flipAll", BuiltinActionHandlers::flipAll),
      handler("bet", BuiltinActionHandlers::bet),
      handler("doubleBet", BuiltinActionHandlers::doubleBet),
      handler("raiseTo", BuiltinActionHandlers::raiseTo),
      handler("evaluateHand", BuiltinActionHandlers::evaluateHand),
      handler("setVar", BuiltinActionHandlers::setVar),
      handler("setParam", BuiltinActionHandlers::setParam),
      handler("compute", BuiltinActionHandlers::compute),
      handler("setResult", BuiltinActionHandlers::setResult),
      handler("addScore", BuiltinActionHandlers::addScore),
      handler("payout", BuiltinActionHandlers::payout),
      handler("buildDeck", BuiltinActionHandlers::buildDeck),
      handler("shuffle", BuiltinActionHandlers::shuffle),
      handler("removeGroup", BuiltinActionHandlers::removeGroup),
      handler("clearAllZones", BuiltinActionHandlers::clearAllZones),
      handler("addBalance", BuiltinActionHandlers::addBalance),
      handler("setActive", BuiltinActionHandlers::setActive),
      handler("clearResults", (ctx, ignored) -> ctx.state().clearRoundResults()),
      handler("depositToPool", BuiltinActionHandlers::depositToPool),
      handler("awardPool", BuiltinActionHandlers::awardPool),
      handler("splitPool", BuiltinActionHandlers::splitPool),
      handler("resetPool", BuiltinActionHandlers::resetPool),
      handler("collectBetsToPool", BuiltinActionHandlers::collectBetsToPool),
      handler("clearZone", BuiltinActionHandlers::clearZone),
      handler("triggerEffect", BuiltinActionHandlers::triggerEffect),
      handler("consumeTurnEffects", BuiltinActionHandlers::consumeTurnEffects));

  private BuiltinActionHandlers() {}

  static void registerAll(ActionRegistry registry) {
    STANDARD_HANDLERS.forEach(registry::register);
  }

  static List<String> standardActionIds() {
    return STANDARD_HANDLERS.stream().map(ActionHandler::id).toList();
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

  private static void deal(ActionContext ctx, Map<String, Object> p) {
    String from = ctx.resolveString(p.get("from"));
    String to = ctx.resolveString(p.get("to"));
    int amount = ctx.resolveInt(p.get("amount"), 1);
    boolean faceUp = "up".equals(ctx.resolveString(p.get("face")));

    ZoneState source = ctx.state().zone(from);
    ZoneState target = ctx.state().zone(to);

    for (int i = 0; i < amount && !source.isEmpty(); i++) {
      CardInstance card = source.drawFromTop();
      card.setFaceUp(faceUp);
      target.addToTop(card);
      ctx.fireAutoTriggerForArrival(card, from, to);
    }
  }

  private static void move(ActionContext ctx, Map<String, Object> p) {
    String from = ctx.resolveString(p.get("from"));
    String to = ctx.resolveString(p.get("to"));
    String cardId = ctx.resolveString(p.get("cardId"));

    ZoneState source = ctx.state().zone(from);
    ZoneState target = ctx.state().zone(to);

    CardInstance toMove = null;
    for (CardInstance ci : source.cards()) {
      if (ci.instanceId().equals(cardId) || ci.cardTypeId().equals(cardId)) {
        toMove = ci;
        break;
      }
    }
    if (toMove != null) {
      source.remove(toMove);
      target.addToTop(toMove);
      ctx.fireAutoTriggerForArrival(toMove, from, to);
    }
  }

  private static void flip(ActionContext ctx, Map<String, Object> p) {
    String zone = ctx.resolveString(p.get("zone"));
    int index = ctx.resolveInt(p.get("index"), -1);
    ZoneState zs = ctx.state().zone(zone);
    if (index >= 0 && index < zs.size()) {
      zs.get(index).flip();
    } else if (!zs.isEmpty()) {
      zs.peekTop().flip();
    }
  }

  private static void flipAll(ActionContext ctx, Map<String, Object> p) {
    String zone = ctx.resolveString(p.get("zone"));
    ZoneState zs = ctx.state().zone(zone);
    for (CardInstance ci : zs.cards()) {
      ci.setFaceUp(true);
    }
  }

  private static void bet(ActionContext ctx, Map<String, Object> p) {
    String playerId = ctx.resolveString(p.get("player"));
    int amount = ctx.clampToBetLimits(ctx.resolveInt(p.get("amount"), 0));
    PlayerState ps = ctx.state().player(playerId);
    ps.setCurrentBet(amount);
    ps.addBalance(-amount);
  }

  private static void doubleBet(ActionContext ctx, Map<String, Object> p) {
    String playerId = ctx.resolveString(p.get("player"));
    PlayerState ps = ctx.state().player(playerId);
    int additional = ps.currentBet();
    ps.addBalance(-additional);
    ps.setCurrentBet(ps.currentBet() + additional);
  }

  private static void raiseTo(ActionContext ctx, Map<String, Object> p) {
    String playerId = ctx.resolveString(p.get("player"));
    int newTotal = ctx.resolveInt(p.get("amount"), 0);
    PlayerState ps = ctx.state().player(playerId);
    int additional = newTotal - ps.currentBet();
    if (additional > 0) {
      ps.addBalance(-additional);
    }
    ps.setCurrentBet(newTotal);
  }

  private static void evaluateHand(ActionContext ctx, Map<String, Object> p) {
    String zone = ctx.resolveString(p.get("zone"));
    String variable = ctx.resolveString(p.get("variable"));
    int total = ctx.evaluator().computeHandTotal(zone);
    ctx.state().setVariable(variable, total);
  }

  private static void setVar(ActionContext ctx, Map<String, Object> p) {
    String variable = ctx.resolveString(p.get("variable"));
    Object value = p.get("value");
    ctx.state().setVariable(variable, value);
  }

  private static void setParam(ActionContext ctx, Map<String, Object> p) {
    String name = ctx.resolveString(p.get("name"));
    Object value = p.get("value");
    ctx.state().setParam(name, value);
  }

  private static void setResult(ActionContext ctx, Map<String, Object> p) {
    String playerId = ctx.resolveString(p.get("player"));
    String result = ctx.resolveString(p.get("result"));
    ctx.state().setRoundResult(playerId, result);
  }

  private static void payout(ActionContext ctx, Map<String, Object> p) {
    String playerId = ctx.resolveString(p.get("player"));
    double multiplier = ctx.resolveDouble(p.get("multiplier"), 0);
    PlayerState ps = ctx.state().player(playerId);
    int payout = (int) (ps.currentBet() * multiplier);
    ps.addBalance(payout);
  }

  private static void buildDeck(ActionContext ctx, Map<String, Object> p) {
    String deckId = ctx.resolveString(p.get("deck"));
    String zoneId = ctx.resolveString(p.get("zone"));

    DeckDefinition deckDef = ctx.state().definition().decks().get(deckId);
    if (deckDef == null) {
      throw new RuntimeException("Unknown deck: " + deckId);
    }

    ZoneState zone = ctx.state().zone(zoneId);
    zone.clear();

    for (DeckDefinition.DeckEntry entry : deckDef.cards()) {
      CardTemplate template = ctx.state().getCardTemplate(entry.cardTypeId());
      if (template == null) {
        throw new RuntimeException("Unknown card type: " + entry.cardTypeId());
      }
      for (int i = 0; i < entry.count(); i++) {
        zone.addToTop(ctx.state().createCardInstance(entry.cardTypeId(), false));
      }
    }
  }

  private static void shuffle(ActionContext ctx, Map<String, Object> p) {
    String zoneId = ctx.resolveString(p.get("zone"));
    ctx.state().zone(zoneId).shuffle(ctx.state().random());
  }

  private static void moveMatching(ActionContext ctx, Map<String, Object> p) {
    String from = ctx.resolveString(p.get("from"));
    String to = ctx.resolveString(p.get("to"));
    String property = ctx.resolveString(p.get("property"));
    String value = ctx.resolveString(p.get("value"));
    boolean faceUp = !"down".equals(ctx.resolveString(p.get("face")));
    String countVar = ctx.resolveString(p.get("countVar"));

    ZoneState source = ctx.state().zone(from);
    ZoneState target = ctx.state().zone(to);

    List<CardInstance> toMove = new ArrayList<>();
    for (CardInstance ci : source.cards()) {
      CardTemplate t = ctx.state().getCardTemplate(ci.cardTypeId());
      if (t != null && value.equals(ctx.evaluator().getCardProperty(t, property))) {
        toMove.add(ci);
      }
    }
    for (CardInstance ci : toMove) {
      source.remove(ci);
      ci.setFaceUp(faceUp);
      target.addToTop(ci);
    }
    if (countVar != null) {
      ctx.state().setVariable(countVar, toMove.size());
    }
  }

  private static void drawRandom(ActionContext ctx, Map<String, Object> p) {
    String from = ctx.resolveString(p.get("from"));
    String to = ctx.resolveString(p.get("to"));
    boolean faceUp = "up".equals(ctx.resolveString(p.get("face")));

    ZoneState source = ctx.state().zone(from);
    ZoneState target = ctx.state().zone(to);

    if (!source.isEmpty()) {
      CardInstance card = source.drawRandom(ctx.state().random());
      card.setFaceUp(faceUp);
      target.addToTop(card);
      ctx.fireAutoTriggerForArrival(card, from, to);
    }
  }

  private static void compute(ActionContext ctx, Map<String, Object> p) {
    String variable = ctx.resolveString(p.get("variable"));
    String expression = ctx.resolveString(p.get("expression"));
    Object result = ctx.evaluator().evaluate(expression);
    ctx.state().setVariable(variable, result);
  }

  private static void addScore(ActionContext ctx, Map<String, Object> p) {
    String playerId = ctx.resolveString(p.get("player"));
    int amount = ctx.resolveInt(p.get("amount"), 1);
    ctx.state().player(playerId).addScore(amount);
  }

  private static void removeGroup(ActionContext ctx, Map<String, Object> p) {
    String zoneId = ctx.resolveString(p.get("zone"));
    int groupSize = ctx.resolveInt(p.get("groupSize"), DEFAULT_REMOVE_GROUP_SIZE);
    String rankVar = ctx.resolveString(p.get("rankVar"));
    String resultVar = ctx.resolveString(p.get("resultVar"));
    String toZone = ctx.resolveString(p.get("to"));

    ZoneState zone = ctx.state().zone(zoneId);

    Map<String, List<CardInstance>> byRank = new LinkedHashMap<>();
    for (CardInstance ci : zone.cards()) {
      CardTemplate t = ctx.state().getCardTemplate(ci.cardTypeId());
      if (t != null) {
        byRank.computeIfAbsent(t.rank(), k -> new ArrayList<>()).add(ci);
      }
    }

    boolean found = false;
    for (Map.Entry<String, List<CardInstance>> entry : byRank.entrySet()) {
      if (entry.getValue().size() >= groupSize) {
        List<CardInstance> group = entry.getValue().subList(0, groupSize);
        for (CardInstance ci : new ArrayList<>(group)) {
          zone.remove(ci);
          if (toZone != null) {
            ctx.state().zone(toZone).addToTop(ci);
          }
        }
        if (rankVar != null) {
          ctx.state().setVariable(rankVar, entry.getKey());
        }
        found = true;
        break;
      }
    }
    if (resultVar != null) {
      ctx.state().setVariable(resultVar, found);
    }
    if (!found && rankVar != null) {
      ctx.state().setVariable(rankVar, null);
    }
  }

  private static void addBalance(ActionContext ctx, Map<String, Object> p) {
    String playerId = ctx.resolveString(p.get("player"));
    int amount = ctx.resolveInt(p.get("amount"), 0);
    ctx.state().player(playerId).addBalance(amount);
  }

  private static void setActive(ActionContext ctx, Map<String, Object> p) {
    String playerId = ctx.resolveString(p.get("player"));
    Object activeVal = p.get("active");
    boolean active = !(activeVal instanceof Boolean b) || b;
    ctx.state().player(playerId).setActive(active);
  }

  private static void clearAllZones(ActionContext ctx, Map<String, Object> ignored) {
    for (ZoneState zs : ctx.state().zones().values()) {
      zs.clear();
    }
    for (PlayerState ps : ctx.state().players().values()) {
      ps.setCurrentBet(0);
    }
    ctx.state().clearSeatBettingActions();
  }

  private static void depositToPool(ActionContext ctx, Map<String, Object> p) {
    String poolId = ctx.resolveString(p.get("pool"));
    String playerId = ctx.resolveString(p.get("player"));
    int amount = ctx.resolveInt(p.get("amount"), 0);
    if (amount <= 0) {
      return;
    }
    PlayerState ps = ctx.state().player(playerId);
    int actual = Math.min(amount, ps.balance());
    ps.addBalance(-actual);
    ps.setCurrentBet(ps.currentBet() + actual);
    ctx.state().addToPool(poolId, actual);
  }

  private static void awardPool(ActionContext ctx, Map<String, Object> p) {
    String poolId = ctx.resolveString(p.get("pool"));
    String playerId = ctx.resolveString(p.get("player"));
    for (PlayerState ps : ctx.state().players().values()) {
      if (ps.currentBet() > 0) {
        ctx.state().addToPool(poolId, ps.currentBet());
        ps.setCurrentBet(0);
      }
    }
    int poolTotal = ctx.state().poolValue(poolId);
    ctx.state().player(playerId).addBalance(poolTotal);
    ctx.state().setPoolValue(poolId, 0);
  }

  @SuppressWarnings("unchecked")
  private static void splitPool(ActionContext ctx, Map<String, Object> p) {
    String fromPool = ctx.resolveString(p.get("pool"));
    List<String> intoPools = (List<String>) p.get("into");
    if (intoPools == null || intoPools.isEmpty()) {
      return;
    }
    for (PlayerState ps : ctx.state().players().values()) {
      if (ps.currentBet() > 0) {
        ctx.state().addToPool(fromPool, ps.currentBet());
        ps.setCurrentBet(0);
      }
    }
    int total = ctx.state().poolValue(fromPool);
    int numPools = intoPools.size();
    int base = total / numPools;
    int remainder = total % numPools;
    ctx.state().setPoolValue(fromPool, 0);
    for (int i = 0; i < intoPools.size(); i++) {
      ctx.state().addToPool(intoPools.get(i), base + (i < remainder ? 1 : 0));
    }
  }

  private static void resetPool(ActionContext ctx, Map<String, Object> p) {
    ctx.resolveString(p.get("pool"));
    ctx.state().resetPools();
    for (PlayerState ps : ctx.state().players().values()) {
      ps.setCurrentBet(0);
    }
  }

  private static void clearZone(ActionContext ctx, Map<String, Object> p) {
    String zoneId = ctx.resolveString(p.get("zone"));
    ctx.state().zone(zoneId).clear();
  }

  private static void collectBetsToPool(ActionContext ctx, Map<String, Object> p) {
    ctx.state().clearSeatBettingActions();
    String poolId = ctx.resolveString(p.get("pool"));
    for (PlayerState ps : ctx.state().players().values()) {
      if (ps.currentBet() > 0) {
        ctx.state().addToPool(poolId, ps.currentBet());
        ps.setCurrentBet(0);
      }
    }
  }

  private static void consumeTurnEffects(ActionContext ctx, Map<String, Object> p) {
    String skipVar = ctx.resolveString(p.get("skipVariable"));
    String penaltyVar = ctx.resolveString(p.get("drawPenaltyVariable"));
    String directionVar = ctx.resolveString(p.get("directionVariable"));
    String drawSource = ctx.resolveString(p.get("drawSource"));
    if (drawSource == null || drawSource.isBlank()) {
      drawSource = "drawPile";
    }
    String handTemplate = ctx.resolveString(p.get("handZone"));
    if (handTemplate == null || handTemplate.isBlank()) {
      handTemplate = "hand_{player}";
    }

    TurnStructure ephemeral = new TurnStructure(
        null, directionVar, skipVar, penaltyVar, null, null, null, null);
    TurnStructureExecutor tse =
        new TurnStructureExecutor(ctx.state(), ctx.evaluator(), ctx.executor());

    int safety = TURN_EFFECT_CONSUMPTION_SAFETY_ITERATIONS;
    while (safety-- > 0) {
      if (tse.checkAndHandleSkip(ephemeral)) {
        continue;
      }
      String currentPlayer = tse.currentPlayerId();
      String handZone = handTemplate.replace("{player}", currentPlayer);
      boolean advanceSeatAfterPenalty = handTemplate.contains("{player}");
      if (tse.checkAndHandleDrawPenalty(ephemeral, drawSource, handZone, advanceSeatAfterPenalty)) {
        continue;
      }
      return;
    }
    throw new RuntimeException(
        "consumeTurnEffects: runaway loop — check that skip/penalty variables are not being "
            + "re-set by a trigger fired during consumption");
  }

  private static void triggerEffect(ActionContext ctx, Map<String, Object> p) {
    CardEffectTrigger trigger = CardEffectTrigger.fromJsonName(ctx.resolveString(p.get("trigger")))
        .orElse(CardEffectTrigger.ON_PLAY);

    String zoneId = ctx.resolveString(p.get("zone"));
    if (zoneId != null && !zoneId.isBlank()) {
      ZoneState zs = ctx.state().zone(zoneId);
      if (zs != null && !zs.isEmpty()) {
        ctx.fireCardEffect(zs.peekTop(), trigger, null, zoneId);
      }
      return;
    }

    String cardId = ctx.resolveString(p.get("cardId"));
    if (cardId != null && !cardId.isBlank()) {
      CardInstance found = ctx.findCardAcrossZones(cardId);
      if (found != null) {
        ctx.fireCardEffect(found, trigger, null, null);
      }
      return;
    }

    String rank = ctx.resolveString(p.get("rank"));
    if (rank != null && !rank.isBlank()) {
      ctx.fireEffectForRank(rank, trigger);
    }
  }

  @FunctionalInterface
  private interface ActionApplier {
    void execute(ActionContext ctx, Map<String, Object> params);
  }
}
