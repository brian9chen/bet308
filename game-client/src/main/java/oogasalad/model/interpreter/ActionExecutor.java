package oogasalad.model.interpreter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import oogasalad.model.authoring.CardEffect;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.DeckDefinition;
import oogasalad.model.authoring.Step;
import oogasalad.model.authoring.TurnStructure;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.engine.effects.CardEffectContext;
import oogasalad.model.engine.effects.CardEffectEngine;
import oogasalad.model.engine.effects.CardEffectRegistry;
import oogasalad.model.engine.effects.CardEffectTrigger;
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

  private static final Consumer<Step> NO_OP_ENQUEUER = step -> {};

  private final GameState state;
  private final ExpressionEvaluator evaluator;
  private final CardEffectEngine cardEffectEngine;
  private Consumer<Step> stepEnqueuer;

  /**
   * Convenience constructor that installs a default {@link CardEffectEngine} populated with the
   * built-in handlers and a no-op step enqueuer. Retained for existing callers and tests; the
   * engine is wired explicitly in production.
   */
  public ActionExecutor(GameState state, ExpressionEvaluator evaluator) {
    this(state, evaluator, new CardEffectEngine(CardEffectRegistry.withBuiltins()), NO_OP_ENQUEUER);
  }

  public ActionExecutor(
      GameState state,
      ExpressionEvaluator evaluator,
      CardEffectEngine cardEffectEngine,
      Consumer<Step> stepEnqueuer) {
    this.state = Objects.requireNonNull(state, "state");
    this.evaluator = Objects.requireNonNull(evaluator, "evaluator");
    this.cardEffectEngine = Objects.requireNonNull(cardEffectEngine, "cardEffectEngine");
    this.stepEnqueuer = stepEnqueuer == null ? NO_OP_ENQUEUER : stepEnqueuer;
  }

  /**
   * Replaces the step enqueuer used when dispatching card effects. Invoked by {@code
   * AuthoredGameEngine} after the interpreter is constructed so handlers can push follow-up
   * steps (e.g. an {@code askAction} for color choice) onto the live interpreter stack.
   */
  public void setStepEnqueuer(Consumer<Step> stepEnqueuer) {
    this.stepEnqueuer = stepEnqueuer == null ? NO_OP_ENQUEUER : stepEnqueuer;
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
      case "triggerEffect" -> executeTriggerEffect(raw);
      case "consumeTurnEffects" -> executeConsumeTurnEffects(raw);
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
      fireAutoTriggerForArrival(card, from, to);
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
      fireAutoTriggerForArrival(toMove, from, to);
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
      fireAutoTriggerForArrival(card, from, to);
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
   * Fires a card effect declared on an authored {@code cardEffects} block, explicitly requested
   * from phase JSON. Parameters:
   *
   * <ul>
   *   <li>{@code trigger} — trigger name matching {@link CardEffectTrigger#jsonName()} (default
   *       {@code onPlay}). Unknown values are a no-op.
   *   <li>{@code zone} — when present, the top card of this zone is used. Convenient for
   *       post-play dispatch right after a {@code move}/{@code deal} into a discard pile.
   *   <li>{@code cardId} — alternatively, a card instance or type id to search for across all
   *       zones.
   *   <li>{@code rank} — alternatively, fire the effect for a rank string directly with no
   *       associated card instance.
   * </ul>
   *
   * <p>Exactly one of {@code zone}, {@code cardId}, {@code rank} should be provided. When multiple
   * are present, {@code zone} wins, then {@code cardId}, then {@code rank}. Missing effect
   * declarations (e.g. no entry for the rank in {@code cardEffects}) silently no-op so authors
   * can safely invoke this on every played card.
   */
  /**
   * Consumes effect-written turn flags (skip, draw penalty) so card authors don't have to
   * reimplement the "did someone set skipNext? okay advance past them" block in every game's
   * phase JSON. Delegates the actual semantics to {@link TurnStructureExecutor#checkAndHandleSkip}
   * and {@link TurnStructureExecutor#checkAndHandleDrawPenalty(TurnStructure, String, String,
   * boolean)}, looping until neither consumer fires so chained effects (e.g. skip followed by a
   * penalty on the new current player) all settle before returning.
   *
   * <p>Accepts inline params rather than requiring a {@code turnStructure} block on the game
   * definition:
   * <ul>
   *   <li>{@code skipVariable} — runtime variable holding the skip flag (optional, no-op if
   *       absent)</li>
   *   <li>{@code drawPenaltyVariable} — runtime variable holding the pending penalty count
   *       (optional, no-op if absent)</li>
   *   <li>{@code directionVariable} — runtime variable holding the turn direction (optional,
   *       defaults to +1)</li>
   *   <li>{@code drawSource} — zone id to pull penalty cards from (defaults to
   *       {@code "drawPile"})</li>
   *   <li>{@code handZone} — zone id that receives penalty cards; use {@code "{player}"} as a
   *       placeholder for the current player's id (defaults to {@code "hand_{player}"}). If the
   *       template contains {@code "{player}"}, paying the penalty advances {@code turnIndex}
   *       (UNO-style). A fixed zone like {@code dealerHand} does not advance the seat.</li>
   * </ul>
   */
  private void executeConsumeTurnEffects(Map<String, Object> p) {
    String skipVar = resolveString(p.get("skipVariable"));
    String penaltyVar = resolveString(p.get("drawPenaltyVariable"));
    String directionVar = resolveString(p.get("directionVariable"));
    String drawSource = resolveString(p.get("drawSource"));
    if (drawSource == null || drawSource.isBlank()) {
      drawSource = "drawPile";
    }
    String handTemplate = resolveString(p.get("handZone"));
    if (handTemplate == null || handTemplate.isBlank()) {
      handTemplate = "hand_{player}";
    }

    TurnStructure ephemeral = new TurnStructure(
        null, directionVar, skipVar, penaltyVar, null, null, null, null);
    TurnStructureExecutor tse = new TurnStructureExecutor(state, evaluator, this);

    int safety = 64;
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

  private void executeTriggerEffect(Map<String, Object> p) {
    CardEffectTrigger trigger = CardEffectTrigger.fromJsonName(resolveString(p.get("trigger")))
        .orElse(CardEffectTrigger.ON_PLAY);

    String zoneId = resolveString(p.get("zone"));
    if (zoneId != null && !zoneId.isBlank()) {
      ZoneState zs = state.zone(zoneId);
      if (zs != null && !zs.isEmpty()) {
        fireCardEffect(zs.peekTop(), trigger, null, zoneId);
      }
      return;
    }

    String cardId = resolveString(p.get("cardId"));
    if (cardId != null && !cardId.isBlank()) {
      CardInstance found = findCardAcrossZones(cardId);
      if (found != null) {
        fireCardEffect(found, trigger, null, null);
      }
      return;
    }

    String rank = resolveString(p.get("rank"));
    if (rank != null && !rank.isBlank()) {
      fireEffectForRank(rank, trigger);
    }
  }

  private CardInstance findCardAcrossZones(String cardId) {
    for (ZoneState zs : state.zones().values()) {
      for (CardInstance ci : zs.cards()) {
        if (ci.instanceId().equals(cardId) || ci.cardTypeId().equals(cardId)) {
          return ci;
        }
      }
    }
    return null;
  }

  private void fireEffectForRank(String rank, CardEffectTrigger trigger) {
    Map<String, CardEffect> effectsByRank = state.definition().cardEffects();
    if (effectsByRank == null) {
      return;
    }
    CardEffect effect = effectsByRank.get(rank);
    if (effect == null) {
      return;
    }
    String actor = state.activePlayerId();
    CardEffectEngine.EffectContextBuilder builder = (firedTrigger, effectParams) ->
        new CardEffectContext(
            firedTrigger, null, actor, null, null, effectParams,
            state, evaluator, this, stepEnqueuer);
    cardEffectEngine.fire(effect, trigger, builder);
  }

  /**
   * Resolves {@code onPlay} effects for the top card of {@code zoneId} by dispatching through the
   * {@link CardEffectEngine}. Intended as a post-move hook for {@code TurnStructureExecutor} and
   * the {@code triggerEffect} action; individual handlers (skip, reverse, penaltyDraw, …) own the
   * actual semantics.
   *
   * <p>No-op when the zone is missing/empty, the card has no template, or the game definition
   * declares no effect for the card's rank.
   */
  public void resolveCardEffects(String zoneId) {
    ZoneState zs = state.zone(zoneId);
    if (zs == null || zs.isEmpty()) {
      return;
    }
    fireCardEffect(zs.peekTop(), CardEffectTrigger.ON_PLAY, null, zoneId);
  }

  /**
   * Fires the trigger associated with the target zone's {@link ZoneDefinition#effectRole()
   * effectRole} after a card has just landed there. No-op when the zone has {@link
   * ZoneDefinition.EffectRole#NONE NONE} (the default), when the zone is unknown, or when no
   * effect is declared for the card's rank.
   *
   * <p>Called from {@link #executeDeal}, {@link #executeDrawRandom}, and {@link #executeMove}
   * so authored games opt into auto-firing purely through zone metadata without touching phase
   * JSON — while games that prefer to stay in control can leave {@code effectRole} on
   * {@code NONE} and invoke effects explicitly via the {@code triggerEffect} action.
   */
  private void fireAutoTriggerForArrival(CardInstance card, String sourceZoneId, String targetZoneId) {
    ZoneDefinition zd = zoneDefinitionFor(targetZoneId);
    if (zd == null) {
      return;
    }
    CardEffectTrigger trigger = switch (zd.effectRole()) {
      case HAND -> CardEffectTrigger.ON_DRAW;
      case PLAY -> CardEffectTrigger.ON_PLAY;
      case DISCARD -> CardEffectTrigger.ON_DISCARD;
      case NONE -> null;
    };
    if (trigger == null) {
      return;
    }
    fireCardEffect(card, trigger, sourceZoneId, targetZoneId);
  }

  /**
   * Looks up the {@link ZoneDefinition} that produced {@code runtimeZoneId}. For {@code perPlayer}
   * zones the runtime id has the pattern {@code <defId>_<playerId>}; we fall back to the prefix
   * before the first underscore when an exact match isn't found.
   */
  private ZoneDefinition zoneDefinitionFor(String runtimeZoneId) {
    if (runtimeZoneId == null) {
      return null;
    }
    Map<String, ZoneDefinition> defs = state.definition().zones();
    if (defs == null) {
      return null;
    }
    ZoneDefinition exact = defs.get(runtimeZoneId);
    if (exact != null) {
      return exact;
    }
    int underscore = runtimeZoneId.indexOf('_');
    if (underscore > 0) {
      ZoneDefinition prefix = defs.get(runtimeZoneId.substring(0, underscore));
      if (prefix != null && prefix.perPlayer()) {
        return prefix;
      }
    }
    return null;
  }

  /**
   * Dispatches the effect (if any) declared for {@code card}'s rank through the {@link
   * CardEffectEngine}. Caller supplies the trigger and the zones involved in the move; the
   * {@link CardEffectContext} handed to each handler bundles those along with runtime hooks.
   */
  public void fireCardEffect(
      CardInstance card,
      CardEffectTrigger trigger,
      String sourceZoneId,
      String targetZoneId) {
    if (card == null) {
      return;
    }
    CardTemplate template = state.getCardTemplate(card.cardTypeId());
    if (template == null) {
      return;
    }
    Map<String, CardEffect> effectsByRank = state.definition().cardEffects();
    if (effectsByRank == null || effectsByRank.isEmpty()) {
      return;
    }
    CardEffect effect = effectsByRank.get(template.rank());
    if (effect == null) {
      return;
    }
    String actor = state.activePlayerId();
    CardEffectEngine.EffectContextBuilder builder = (firedTrigger, effectParams) ->
        new CardEffectContext(
            firedTrigger, card, actor, sourceZoneId, targetZoneId, effectParams,
            state, evaluator, this, stepEnqueuer);
    cardEffectEngine.fire(effect, trigger, builder);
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
