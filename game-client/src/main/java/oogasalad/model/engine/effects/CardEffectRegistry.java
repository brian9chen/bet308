package oogasalad.model.engine.effects;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import oogasalad.model.engine.effects.builtin.AddScoreHandler;
import oogasalad.model.engine.effects.builtin.ChooseColorHandler;
import oogasalad.model.engine.effects.builtin.ExtraTurnHandler;
import oogasalad.model.engine.effects.builtin.ForceSwapHandler;
import oogasalad.model.engine.effects.builtin.PenaltyDrawHandler;
import oogasalad.model.engine.effects.builtin.ReverseDirectionHandler;
import oogasalad.model.engine.effects.builtin.SetVarHandler;
import oogasalad.model.engine.effects.builtin.SkipNextHandler;

/**
 * Indexes {@link CardEffectHandler}s by their descriptor id and serves as the shared catalog used
 * by both the runtime ({@link CardEffectEngine} dispatch) and the authoring UI (effect-type
 * dropdowns, parameter forms). Iteration order matches registration order.
 *
 * <p>Use {@link #withBuiltins()} to obtain a registry preloaded with the standard effect set
 * (skip, reverse, penaltyDraw, chooseColor, setVar, addScore, extraTurn, forceSwap). Additional
 * handlers can be registered after construction.
 */
public final class CardEffectRegistry {

  private final Map<String, CardEffectHandler> byId = new LinkedHashMap<>();

  /**
   * Registers a handler. Throws when an id is registered more than once — duplicates are almost
   * always a bug rather than an intentional override, and silent overwrites would mask config
   * mistakes.
   */
  public void register(CardEffectHandler handler) {
    Objects.requireNonNull(handler, "handler");
    String id = handler.describe().id();
    if (byId.containsKey(id)) {
      throw new IllegalStateException(
          "Card effect type already registered: '" + id + "' "
              + "(existing=" + byId.get(id).getClass().getName()
              + ", incoming=" + handler.getClass().getName() + ")");
    }
    byId.put(id, handler);
  }

  /** Returns the handler for the given effect type id, or empty when unregistered. */
  public Optional<CardEffectHandler> find(String id) {
    if (id == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(byId.get(id));
  }

  /**
   * Returns the handler for the given effect type id or throws.
   *
   * @throws IllegalArgumentException when {@code id} is unregistered
   */
  public CardEffectHandler require(String id) {
    return find(id).orElseThrow(() ->
        new IllegalArgumentException("Unknown card effect type: '" + id + "'. "
            + "Known types: " + byId.keySet()));
  }

  /** Returns true when a handler for {@code id} is registered. */
  public boolean contains(String id) {
    return id != null && byId.containsKey(id);
  }

  /** Returns all registered handlers in registration order. */
  public Collection<CardEffectHandler> all() {
    return Collections.unmodifiableCollection(byId.values());
  }

  /** Returns the descriptors of all registered handlers, in registration order. */
  public List<CardEffectTypeDescriptor> descriptors() {
    return byId.values().stream().map(CardEffectHandler::describe).toList();
  }

  /** Returns the number of registered handlers. */
  public int size() {
    return byId.size();
  }

  /**
   * Returns a registry preloaded with the standard built-in effect handlers. Convenience for
   * production wiring; tests typically construct an empty registry and register only what they
   * need.
   */
  public static CardEffectRegistry withBuiltins() {
    CardEffectRegistry r = new CardEffectRegistry();
    r.register(new SkipNextHandler());
    r.register(new ReverseDirectionHandler());
    r.register(new PenaltyDrawHandler());
    r.register(new ChooseColorHandler());
    r.register(new SetVarHandler());
    r.register(new AddScoreHandler());
    r.register(new ExtraTurnHandler());
    r.register(new ForceSwapHandler());
    return r;
  }
}
