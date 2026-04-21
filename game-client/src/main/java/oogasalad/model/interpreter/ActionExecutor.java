package oogasalad.model.interpreter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.DeckDefinition;
import oogasalad.model.authoring.Step;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.model.runtime.ZoneState;

/**
 * Executes built-in game actions against the runtime {@link GameState}. Each action is dispatched
 * by name and reads its parameters from a resolved parameter map.
 *
 * @author Michael Lei
 */
public class ActionExecutor {

  private final GameState state;
  private final ExpressionEvaluator evaluator;

  public ActionExecutor(GameState state, ExpressionEvaluator evaluator) {
    this.state = state;
    this.evaluator = evaluator;
  }

  /**
   * Executes an action step. The parameter values should already have string interpolation applied.
   */
  public void execute(Step.Action step) {
    String action = step.action();
    Map<String, Object> raw = step.params();
    switch (action) {
      case "deal" -> executeDeal(raw);
      case "move" -> executeMove(raw);
      case "moveMatching" -> executeMoveMatching(raw);
      case "drawRandom" -> executeDrawRandom(raw);
      case "flip" -> executeFlip(raw);
      case "flipAll" -> executeFlipAll(raw);
      case "bet" -> executeBet(raw);
      case "doubleBet" -> executeDoubleBet(raw);
      case "raiseTo" -> executeRaiseTo(raw);
      case "evaluateHand" -> executeEvaluateHand(raw);
      case "setVar" -> executeSetVar(raw);
      case "setParam" -> executeSetParam(raw);
      case "compute" -> executeCompute(raw);
      case "setResult" -> executeSetResult(raw);
      case "addScore" -> executeAddScore(raw);
      case "payout" -> executePayout(raw);
      case "buildDeck" -> executeBuildDeck(raw);
      case "shuffle" -> executeShuffle(raw);
      case "removeGroup" -> executeRemoveGroup(raw);
      case "clearAllZones" -> executeClearAllZones();
      case "addBalance" -> executeAddBalance(raw);
      case "setActive" -> executeSetActive(raw);
      case "clearResults" -> state.clearRoundResults();
      case "depositToPool" -> executeDepositToPool(raw);
      case "awardPool" -> executeAwardPool(raw);
      case "resetPool" -> executeResetPool(raw);
      case "collectBetsToPool" -> executeCollectBetsToPool(raw);
      case "clearZone" -> executeClearZone(raw);
      default -> throw new RuntimeException("Unknown action: " + action);
    }
  }

  private void executeDeal(Map<String, Object> p) {
    String from = resolveString(p.get("from"));
    String to = resolveString(p.get("to"));
    int amount = resolveInt(p.get("amount"), 1);
    boolean faceUp = "up".equals(resolveString(p.get("face")));

    ZoneState source = state.zone(from);
    ZoneState target = state.zone(to);

    for (int i = 0; i < amount && !source.isEmpty(); i++) {
      CardInstance card = source.drawFromTop();
      card.setFaceUp(faceUp);
      target.addToTop(card);
    }
  }

  private void executeMove(Map<String, Object> p) {
    String from = resolveString(p.get("from"));
    String to = resolveString(p.get("to"));
    String cardId = resolveString(p.get("cardId"));

    ZoneState source = state.zone(from);
    ZoneState target = state.zone(to);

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
    }
  }

  private void executeFlip(Map<String, Object> p) {
    String zone = resolveString(p.get("zone"));
    int index = resolveInt(p.get("index"), -1);
    ZoneState zs = state.zone(zone);
    if (index >= 0 && index < zs.size()) {
      zs.get(index).flip();
    } else if (!zs.isEmpty()) {
      zs.peekTop().flip();
    }
  }

  private void executeFlipAll(Map<String, Object> p) {
    String zone = resolveString(p.get("zone"));
    ZoneState zs = state.zone(zone);
    for (CardInstance ci : zs.cards()) {
      ci.setFaceUp(true);
    }
  }

  private void executeBet(Map<String, Object> p) {
    String playerId = resolveString(p.get("player"));
    int amount = resolveInt(p.get("amount"), 0);
    amount = clampToBetLimits(amount);
    PlayerState ps = state.player(playerId);
    ps.setCurrentBet(amount);
    ps.addBalance(-amount);
  }

  /**
   * Clamps a bet amount to the inclusive range {@code [minBet, maxBet]} when either param is
   * defined on the current {@link GameState}. Missing params behave as "no limit" on that side.
   * Acts as a safety net behind authoring-time {@code actionInputs} bounds, protecting against
   * stale data, AI-supplied amounts, or direct engine calls.
   */
  private int clampToBetLimits(int amount) {
    Integer minBet = paramAsIntOrNull("minBet");
    Integer maxBet = paramAsIntOrNull("maxBet");
    int result = amount;
    if (minBet != null && result < minBet) {
      result = minBet;
    }
    if (maxBet != null && result > maxBet) {
      result = maxBet;
    }
    return result;
  }

  private Integer paramAsIntOrNull(String key) {
    Object raw = state.getParam(key);
    if (raw instanceof Number n) {
      return n.intValue();
    }
    if (raw instanceof String s) {
      try {
        return (int) Double.parseDouble(evaluator.interpolate(s).trim());
      } catch (NumberFormatException ignored) {
        return null;
      }
    }
    return null;
  }

  private void executeDoubleBet(Map<String, Object> p) {
    String playerId = resolveString(p.get("player"));
    PlayerState ps = state.player(playerId);
    int additional = ps.currentBet();
    ps.addBalance(-additional);
    ps.setCurrentBet(ps.currentBet() + additional);
  }

  private void executeRaiseTo(Map<String, Object> p) {
    String playerId = resolveString(p.get("player"));
    int newTotal = resolveInt(p.get("amount"), 0);
    PlayerState ps = state.player(playerId);
    int additional = newTotal - ps.currentBet();
    if (additional > 0) {
      ps.addBalance(-additional);
    }
    ps.setCurrentBet(newTotal);
  }

  private void executeEvaluateHand(Map<String, Object> p) {
    String zone = resolveString(p.get("zone"));
    String variable = resolveString(p.get("variable"));
    int total = evaluator.computeHandTotal(zone);
    state.setVariable(variable, total);
  }

  private void executeSetVar(Map<String, Object> p) {
    String variable = resolveString(p.get("variable"));
    Object value = p.get("value");
    state.setVariable(variable, value);
  }

  private void executeSetParam(Map<String, Object> p) {
    String name = resolveString(p.get("name"));
    Object value = p.get("value");
    state.setParam(name, value);
  }

  private void executeSetResult(Map<String, Object> p) {
    String playerId = resolveString(p.get("player"));
    String result = resolveString(p.get("result"));
    state.setRoundResult(playerId, result);
  }

  private void executePayout(Map<String, Object> p) {
    String playerId = resolveString(p.get("player"));
    double multiplier = resolveDouble(p.get("multiplier"), 0);
    PlayerState ps = state.player(playerId);
    int payout = (int) (ps.currentBet() * multiplier);
    ps.addBalance(payout);
  }

  private void executeBuildDeck(Map<String, Object> p) {
    String deckId = resolveString(p.get("deck"));
    String zoneId = resolveString(p.get("zone"));

    DeckDefinition deckDef = state.definition().decks().get(deckId);
    if (deckDef == null) {
      throw new RuntimeException("Unknown deck: " + deckId);
    }

    ZoneState zone = state.zone(zoneId);
    zone.clear();

    for (DeckDefinition.DeckEntry entry : deckDef.cards()) {
      CardTemplate template = state.getCardTemplate(entry.cardTypeId());
      if (template == null) {
        throw new RuntimeException("Unknown card type: " + entry.cardTypeId());
      }
      for (int i = 0; i < entry.count(); i++) {
        zone.addToTop(state.createCardInstance(entry.cardTypeId(), false));
      }
    }
  }

  private void executeShuffle(Map<String, Object> p) {
    String zoneId = resolveString(p.get("zone"));
    state.zone(zoneId).shuffle(state.random());
  }

  private void executeMoveMatching(Map<String, Object> p) {
    String from = resolveString(p.get("from"));
    String to = resolveString(p.get("to"));
    String property = resolveString(p.get("property"));
    String value = resolveString(p.get("value"));
    boolean faceUp = !"down".equals(resolveString(p.get("face")));
    String countVar = resolveString(p.get("countVar"));

    ZoneState source = state.zone(from);
    ZoneState target = state.zone(to);

    List<CardInstance> toMove = new ArrayList<>();
    for (CardInstance ci : source.cards()) {
      CardTemplate t = state.getCardTemplate(ci.cardTypeId());
      if (t != null && value.equals(evaluator.getCardProperty(t, property))) {
        toMove.add(ci);
      }
    }
    for (CardInstance ci : toMove) {
      source.remove(ci);
      ci.setFaceUp(faceUp);
      target.addToTop(ci);
    }
    if (countVar != null) {
      state.setVariable(countVar, toMove.size());
    }
  }

  private void executeDrawRandom(Map<String, Object> p) {
    String from = resolveString(p.get("from"));
    String to = resolveString(p.get("to"));
    boolean faceUp = "up".equals(resolveString(p.get("face")));

    ZoneState source = state.zone(from);
    ZoneState target = state.zone(to);

    if (!source.isEmpty()) {
      CardInstance card = source.drawRandom(state.random());
      card.setFaceUp(faceUp);
      target.addToTop(card);
    }
  }

  private void executeCompute(Map<String, Object> p) {
    String variable = resolveString(p.get("variable"));
    String expression = resolveString(p.get("expression"));
    Object result = evaluator.evaluate(expression);
    state.setVariable(variable, result);
  }

  private void executeAddScore(Map<String, Object> p) {
    String playerId = resolveString(p.get("player"));
    int amount = resolveInt(p.get("amount"), 1);
    state.player(playerId).addScore(amount);
  }

  private void executeRemoveGroup(Map<String, Object> p) {
    String zoneId = resolveString(p.get("zone"));
    int groupSize = resolveInt(p.get("groupSize"), 4);
    String rankVar = resolveString(p.get("rankVar"));
    String resultVar = resolveString(p.get("resultVar"));
    String toZone = resolveString(p.get("to"));

    ZoneState zone = state.zone(zoneId);

    Map<String, List<CardInstance>> byRank = new LinkedHashMap<>();
    for (CardInstance ci : zone.cards()) {
      CardTemplate t = state.getCardTemplate(ci.cardTypeId());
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
            state.zone(toZone).addToTop(ci);
          }
        }
        if (rankVar != null) {
          state.setVariable(rankVar, entry.getKey());
        }
        found = true;
        break;
      }
    }
    if (resultVar != null) {
      state.setVariable(resultVar, found);
    }
    if (!found && rankVar != null) {
      state.setVariable(rankVar, null);
    }
  }

  private void executeAddBalance(Map<String, Object> p) {
    String playerId = resolveString(p.get("player"));
    int amount = resolveInt(p.get("amount"), 0);
    state.player(playerId).addBalance(amount);
  }

  private void executeSetActive(Map<String, Object> p) {
    String playerId = resolveString(p.get("player"));
    Object activeVal = p.get("active");
    boolean active = !(activeVal instanceof Boolean b) || b;
    state.player(playerId).setActive(active);
  }

  private void executeClearAllZones() {
    for (ZoneState zs : state.zones().values()) {
      zs.clear();
    }
    for (PlayerState ps : state.players().values()) {
      ps.setCurrentBet(0);
    }
    state.clearSeatBettingDisplays();
  }

  // ── Pool actions ─────────────────────────────────────────────────────────

  private void executeDepositToPool(Map<String, Object> p) {
    String poolId = resolveString(p.get("pool"));
    String playerId = resolveString(p.get("player"));
    int amount = resolveInt(p.get("amount"), 0);
    if (amount <= 0) {
      return;
    }
    PlayerState ps = state.player(playerId);
    int actual = Math.min(amount, ps.balance());
    ps.addBalance(-actual);
    ps.setCurrentBet(ps.currentBet() + actual);
    state.addToPool(poolId, actual);
  }

  private void executeAwardPool(Map<String, Object> p) {
    String poolId = resolveString(p.get("pool"));
    String playerId = resolveString(p.get("player"));
    // Collect any lingering bets into the pool first
    for (PlayerState ps : state.players().values()) {
      if (ps.currentBet() > 0) {
        state.addToPool(poolId, ps.currentBet());
        ps.setCurrentBet(0);
      }
    }
    int poolTotal = state.poolValue(poolId);
    state.player(playerId).addBalance(poolTotal);
    state.setPoolValue(poolId, 0);
  }

  private void executeResetPool(Map<String, Object> p) {
    String poolId = resolveString(p.get("pool"));
    state.resetPools();
    // Also reset all player bets
    for (PlayerState ps : state.players().values()) {
      ps.setCurrentBet(0);
    }
  }

  private void executeClearZone(Map<String, Object> p) {
    String zoneId = resolveString(p.get("zone"));
    state.zone(zoneId).clear();
  }

  private void executeCollectBetsToPool(Map<String, Object> p) {
    state.clearSeatBettingDisplays();
    String poolId = resolveString(p.get("pool"));
    for (PlayerState ps : state.players().values()) {
      if (ps.currentBet() > 0) {
        state.addToPool(poolId, ps.currentBet());
        ps.setCurrentBet(0);
      }
    }
  }

  /**
   * Executes a draw action from a TurnStructure draw spec into a target zone.
   */
  public void executeTurnDraw(
      oogasalad.model.authoring.TurnStructure.DrawSpec drawSpec, String toZone) {
    String from = drawSpec.from();
    String amountStr = drawSpec.amount();
    int amount;
    try {
      amount = Integer.parseInt(amountStr);
    } catch (NumberFormatException e) {
      Object val = evaluator.evaluate(amountStr);
      amount = val instanceof Number n ? n.intValue() : 1;
    }
    boolean faceUp = "up".equals(drawSpec.face());
    ZoneState source = state.zone(from);
    ZoneState target = state.zone(toZone);
    for (int i = 0; i < amount && !source.isEmpty(); i++) {
      CardInstance card = source.drawFromTop();
      card.setFaceUp(faceUp);
      target.addToTop(card);
    }
  }

  /**
   * Resolves card effects for the top card of a zone. Currently a no-op placeholder for
   * future card-effect-driven logic.
   */
  public void resolveCardEffects(String zoneId) {
    // Card effects are resolved through the CardEffect definitions in GameDefinition.
    // This is a hook for TurnStructureExecutor; specific effect logic would be added here.
  }

  private String resolveString(Object value) {
    if (value == null) {
      return null;
    }
    String s = String.valueOf(value);
    return evaluator.interpolate(s);
  }

  private int resolveInt(Object value, int fallback) {
    if (value instanceof Number n) {
      return n.intValue();
    }
    if (value instanceof String s) {
      String resolved = evaluator.interpolate(s);
      try {
        return (int) Double.parseDouble(resolved);
      } catch (NumberFormatException e) {
        Object variable = state.getVariable(resolved);
        if (variable instanceof Number n) {
          return n.intValue();
        }
      }
    }
    return fallback;
  }

  private double resolveDouble(Object value, double fallback) {
    if (value instanceof Number n) {
      return n.doubleValue();
    }
    if (value instanceof String s) {
      try {
        return Double.parseDouble(evaluator.interpolate(s));
      } catch (NumberFormatException e) {
        return fallback;
      }
    }
    return fallback;
  }
}
