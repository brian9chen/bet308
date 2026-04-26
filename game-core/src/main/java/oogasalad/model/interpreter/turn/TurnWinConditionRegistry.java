package oogasalad.model.interpreter.turn;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Registry for authored turn-structure win condition handlers.
 *
 * @author Allen Yao
 */
public final class TurnWinConditionRegistry {

  private final Map<String, TurnWinConditionHandler> byType = new LinkedHashMap<>();

  /**
   * Registers a win-condition handler.
   *
   * @param handler handler to register
   */
  public void register(TurnWinConditionHandler handler) {
    Objects.requireNonNull(handler, "handler");
    String type = handler.type();
    if (type == null || type.isBlank()) {
      throw new IllegalArgumentException("Turn win condition type is blank");
    }
    if (byType.containsKey(type)) {
      throw new IllegalStateException("Turn win condition already registered: '" + type + "'");
    }
    byType.put(type, handler);
  }

  /**
   * Finds a win-condition handler by type.
   *
   * @param type win-condition type
   * @return matching handler, or empty when unregistered
   */
  public Optional<TurnWinConditionHandler> find(String type) {
    if (type == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(byType.get(type));
  }

  /**
   * Returns whether a win-condition type is registered.
   *
   * @param type win-condition type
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
  public Collection<TurnWinConditionHandler> all() {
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
   * Creates a registry containing standard win-condition handlers.
   *
   * @return registry with built-in win-condition handlers
   */
  public static TurnWinConditionRegistry withBuiltins() {
    TurnWinConditionRegistry registry = new TurnWinConditionRegistry();
    BuiltinTurnWinConditions.registerAll(registry);
    return registry;
  }
}
