package oogasalad.model.engine.effects;

import java.util.Map;
import java.util.Objects;
import oogasalad.model.authoring.CardEffect;
import oogasalad.model.authoring.CardEffect.EffectDescriptor;

/**
 * Dispatches {@link CardEffect} declarations to the {@link CardEffectHandler} registered for each
 * effect type. The engine is the only piece of code that needs to know the dispatch rules
 * (trigger matching, ordering, validation); the {@link CardEffectRegistry} owns the {id → handler}
 * map and individual handlers own their behavior.
 *
 * <p>The engine is intentionally decoupled from how a {@link CardEffectContext} is built: callers
 * pass an {@link EffectContextBuilder} so the engine doesn't have to know about zones, players,
 * or moves. This makes the engine trivially unit-testable and lets Phase B wire it from the
 * interpreter without restructuring.
 */
public final class CardEffectEngine {

  private final CardEffectRegistry registry;
  private final CardEffectValidator validator;

  /** Convenience constructor that builds a default validator from the supplied registry. */
  public CardEffectEngine(CardEffectRegistry registry) {
    this(registry, new CardEffectValidator(registry));
  }

  public CardEffectEngine(CardEffectRegistry registry, CardEffectValidator validator) {
    this.registry = Objects.requireNonNull(registry, "registry");
    this.validator = Objects.requireNonNull(validator, "validator");
  }

  /**
   * Fires every effect declared on {@code effect} when its declared trigger matches
   * {@code firedTrigger}. Effects are validated then dispatched in declaration order. A null
   * {@code effect} (or one with no descriptors) is a no-op.
   *
   * <p>An effect whose declared trigger is {@code null}/blank matches any fired trigger — this
   * lets authors omit the {@code "trigger"} field for effects that should always run.
   *
   * @throws IllegalArgumentException when an effect references an unregistered handler or when
   *     parameter validation fails
   */
  public void fire(
      CardEffect effect,
      CardEffectTrigger firedTrigger,
      EffectContextBuilder contextBuilder) {
    Objects.requireNonNull(firedTrigger, "firedTrigger");
    Objects.requireNonNull(contextBuilder, "contextBuilder");
    if (effect == null || effect.effects() == null || effect.effects().isEmpty()) {
      return;
    }
    if (!triggerMatches(effect.trigger(), firedTrigger)) {
      return;
    }
    for (EffectDescriptor descriptor : effect.effects()) {
      dispatchOne(descriptor, firedTrigger, contextBuilder);
    }
  }

  /**
   * Convenience: looks up the effect block for {@code rank} in the supplied map and fires it.
   * Useful when callers have a {@code Map<rank, CardEffect>} (the shape stored on
   * {@code GameDefinition}).
   */
  public void fireForRank(
      Map<String, CardEffect> effectsByRank,
      String rank,
      CardEffectTrigger firedTrigger,
      EffectContextBuilder contextBuilder) {
    if (effectsByRank == null || rank == null) {
      return;
    }
    fire(effectsByRank.get(rank), firedTrigger, contextBuilder);
  }

  /** Exposes the registry so callers (e.g. authoring UI) can read the catalog. */
  public CardEffectRegistry registry() {
    return registry;
  }

  /** Exposes the validator so the authoring UI can surface errors without throwing. */
  public CardEffectValidator validator() {
    return validator;
  }

  private void dispatchOne(
      EffectDescriptor descriptor,
      CardEffectTrigger firedTrigger,
      EffectContextBuilder contextBuilder) {
    CardEffectHandler handler = registry.require(descriptor.type());
    if (!handler.describe().supports(firedTrigger)) {
      throw new IllegalArgumentException(
          "Effect '" + descriptor.type() + "' does not support trigger '"
              + firedTrigger.jsonName() + "' (supports=" + handler.describe().supportedTriggers()
              + ")");
    }
    validator.validate(descriptor);
    Map<String, Object> params = descriptor.params() == null ? Map.of() : descriptor.params();
    CardEffectContext ctx = contextBuilder.build(firedTrigger, params);
    handler.apply(ctx);
  }

  private static boolean triggerMatches(String declaredTrigger, CardEffectTrigger fired) {
    if (declaredTrigger == null || declaredTrigger.isBlank()) {
      return true;
    }
    return fired.jsonName().equalsIgnoreCase(declaredTrigger.trim());
  }

  /**
   * Constructs a {@link CardEffectContext} for one effect dispatch. Implemented by the caller (the
   * interpreter, or test code) so the engine doesn't need to know about zones, actors, or moves.
   */
  @FunctionalInterface
  public interface EffectContextBuilder {
    CardEffectContext build(CardEffectTrigger trigger, Map<String, Object> effectParams);
  }
}
