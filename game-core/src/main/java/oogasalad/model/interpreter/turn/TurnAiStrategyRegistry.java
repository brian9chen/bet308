package oogasalad.model.interpreter.turn;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Registry for authored AI turn strategy handlers.
 *
 * @author Allen Yao
 */
public final class TurnAiStrategyRegistry {

  private final Map<String, TurnAiStrategyHandler> byType = new LinkedHashMap<>();

  /**
   * Registers a strategy handler.
   *
   * @param handler handler to register
   */
  public void register(TurnAiStrategyHandler handler) {
    Objects.requireNonNull(handler, "handler");
    String type = handler.type();
    if (type == null || type.isBlank()) {
      throw new IllegalArgumentException("Turn AI strategy type is blank");
    }
    if (byType.containsKey(type)) {
      throw new IllegalStateException("Turn AI strategy already registered: '" + type + "'");
    }
    byType.put(type, handler);
  }

  /**
   * Finds a strategy handler by type.
   *
   * @param type strategy type
   * @return matching handler, or empty when unregistered
   */
  public Optional<TurnAiStrategyHandler> find(String type) {
    if (type == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(byType.get(type));
  }

  /**
   * Returns whether a strategy type is registered.
   *
   * @param type strategy type
   * @return true when registered
   */
  public boolean contains(String type) {
    return type != null && byType.containsKey(type);
  }

  /**
   * Returns registered handlers in registration order.
   *
   * @return immutable registered handler view
   */
  public Collection<TurnAiStrategyHandler> all() {
    return Collections.unmodifiableCollection(byType.values());
  }

  /**
   * Returns the number of registered handlers.
   *
   * @return handler count
   */
  public int size() {
    return byType.size();
  }

  /**
   * Creates a registry containing standard AI turn strategies.
   *
   * @return registry with built-in strategy handlers
   */
  public static TurnAiStrategyRegistry withBuiltins() {
    TurnAiStrategyRegistry registry = new TurnAiStrategyRegistry();
    BuiltinTurnAiStrategies.registerAll(registry);
    return registry;
  }
}
