package oogasalad.model.interpreter.actions;

import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import oogasalad.model.authoring.CardEffect;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.Step;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.engine.effects.CardEffectContext;
import oogasalad.model.engine.effects.CardEffectEngine;
import oogasalad.model.engine.effects.CardEffectTrigger;
import oogasalad.model.interpreter.ActionExecutor;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.ZoneState;

/**
 * Runtime collaborators and shared helper operations used by action handlers.
 *
 * @author Allen Yao
 */
public final class ActionContext {

  private static final Consumer<Step> NO_OP_ENQUEUER = step -> {};

  private final GameState state;
  private final ExpressionEvaluator evaluator;
  private final CardEffectEngine cardEffectEngine;
  private final ActionExecutor executor;
  private Consumer<Step> stepEnqueuer;

  /**
   * Creates a context for action handlers executed by one {@link ActionExecutor}.
   *
   * @param state runtime game state to mutate
   * @param evaluator expression evaluator for interpolation and authored expressions
   * @param cardEffectEngine effect engine used by effect-related actions
   * @param executor owning executor, passed through to card-effect contexts
   * @param stepEnqueuer callback for handlers that enqueue follow-up steps
   */
  public ActionContext(
      GameState state,
      ExpressionEvaluator evaluator,
      CardEffectEngine cardEffectEngine,
      ActionExecutor executor,
      Consumer<Step> stepEnqueuer) {
    this.state = Objects.requireNonNull(state, "state");
    this.evaluator = Objects.requireNonNull(evaluator, "evaluator");
    this.cardEffectEngine = Objects.requireNonNull(cardEffectEngine, "cardEffectEngine");
    this.executor = Objects.requireNonNull(executor, "executor");
    setStepEnqueuer(stepEnqueuer);
  }

  /**
   * @return runtime game state
   */
  public GameState state() {
    return state;
  }

  /**
   * @return expression evaluator for the current game state
   */
  public ExpressionEvaluator evaluator() {
    return evaluator;
  }

  /**
   * @return card-effect engine used by effect actions
   */
  public CardEffectEngine cardEffectEngine() {
    return cardEffectEngine;
  }

  /**
   * @return owning action executor
   */
  public ActionExecutor executor() {
    return executor;
  }

  /**
   * Replaces the callback used by handlers that need to enqueue follow-up steps.
   *
   * @param stepEnqueuer callback to install, or null for a no-op callback
   */
  public void setStepEnqueuer(Consumer<Step> stepEnqueuer) {
    this.stepEnqueuer = stepEnqueuer == null ? NO_OP_ENQUEUER : stepEnqueuer;
  }

  /**
   * Converts a value to a string and interpolates runtime variables.
   *
   * @param value raw parameter value
   * @return interpolated string, or null when value is null
   */
  public String resolveString(Object value) {
    if (value == null) {
      return null;
    }
    String s = String.valueOf(value);
    return evaluator.interpolate(s);
  }

  /**
   * Resolves a value as an integer, including numeric strings and variable references.
   *
   * @param value raw parameter value
   * @param fallback value to use when the parameter cannot be parsed
   * @return resolved integer
   */
  public int resolveInt(Object value, int fallback) {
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

  /**
   * Resolves a value as a double.
   *
   * @param value raw parameter value
   * @param fallback value to use when the parameter cannot be parsed
   * @return resolved double
   */
  public double resolveDouble(Object value, double fallback) {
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

  /**
   * Clamps a bet amount to authored {@code minBet} / {@code maxBet} parameters when present.
   *
   * @param amount proposed bet amount
   * @return clamped amount
   */
  public int clampToBetLimits(int amount) {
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

  /**
   * Executes a draw action from a turn-structure draw spec into a target zone.
   *
   * @param drawSpec draw specification from the authored turn structure
   * @param toZone destination zone id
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
   * Resolves on-play effects for the top card of a zone.
   *
   * @param zoneId zone whose top card should fire effects
   */
  public void resolveCardEffects(String zoneId) {
    ZoneState zs = state.zone(zoneId);
    if (zs == null || zs.isEmpty()) {
      return;
    }
    fireCardEffect(zs.peekTop(), CardEffectTrigger.ON_PLAY, null, zoneId);
  }

  /**
   * Fires the zone-role trigger after a card lands in a runtime zone.
   *
   * @param card card that arrived
   * @param sourceZoneId source zone id, or null when none applies
   * @param targetZoneId target zone id
   */
  public void fireAutoTriggerForArrival(
      CardInstance card, String sourceZoneId, String targetZoneId) {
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
   * Dispatches the effect declared for {@code card}'s rank, if any.
   *
   * @param card card whose rank owns the effect
   * @param trigger trigger to fire
   * @param sourceZoneId source zone id, or null when none applies
   * @param targetZoneId target zone id, or null when none applies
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
            state, evaluator, executor, stepEnqueuer);
    cardEffectEngine.fire(effect, trigger, builder);
  }

  /**
   * Searches all zones for a card by instance id or card type id.
   *
   * @param cardId id to search for
   * @return matching card, or null when none is found
   */
  public CardInstance findCardAcrossZones(String cardId) {
    for (ZoneState zs : state.zones().values()) {
      for (CardInstance ci : zs.cards()) {
        if (ci.instanceId().equals(cardId) || ci.cardTypeId().equals(cardId)) {
          return ci;
        }
      }
    }
    return null;
  }

  /**
   * Fires an effect by rank without an associated card instance.
   *
   * @param rank rank whose effect should fire
   * @param trigger trigger to fire
   */
  public void fireEffectForRank(String rank, CardEffectTrigger trigger) {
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
            state, evaluator, executor, stepEnqueuer);
    cardEffectEngine.fire(effect, trigger, builder);
  }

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
}
