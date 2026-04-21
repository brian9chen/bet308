package oogasalad.model.engine.effects;

/**
 * Strategy that executes one named card-effect type. Each implementation owns the behavior for a
 * single effect (e.g. {@code "skipNext"}, {@code "penaltyDraw"}) and self-describes its parameters
 * and supported triggers via {@link #describe()}.
 *
 * <p>This is the open/closed extension point: adding a new effect type means writing a new class
 * implementing this interface and registering it with a {@link CardEffectRegistry}. No existing
 * code (interpreter, executor, authoring panel) needs to change.
 *
 * <p>Implementations should be stateless and thread-confined to the game thread — they should not
 * cache mutable references to {@link CardEffectContext} or its collaborators across calls. All
 * per-invocation state lives on the context.
 */
public interface CardEffectHandler {

  /**
   * Returns the descriptor that identifies this handler and declares its parameters and supported
   * triggers. Must be stable: the registry treats {@link CardEffectTypeDescriptor#id()} as the
   * dispatch key and the authoring UI may cache the descriptor.
   */
  CardEffectTypeDescriptor describe();

  /**
   * Executes the effect against the supplied context. Implementations should mutate state via the
   * collaborators on {@code ctx} and return; throwing indicates an unrecoverable authoring error
   * and will surface as an engine-level failure.
   */
  void apply(CardEffectContext ctx);
}
