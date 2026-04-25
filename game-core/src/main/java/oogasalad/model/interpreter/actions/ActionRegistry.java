package oogasalad.model.interpreter.actions;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Indexes authored action handlers by id. Additional action types are added by registering a new
 * handler instead of editing the executor dispatch path.
 *
 * @author Allen Yao
 */
public final class ActionRegistry {

  private final Map<String, ActionHandler> byId = new LinkedHashMap<>();

  /**
   * Registers a handler, rejecting duplicate ids.
   *
   * @param handler action handler to add
   */
  public void register(ActionHandler handler) {
    Objects.requireNonNull(handler, "handler");
    String id = handler.id();
    if (id == null || id.isBlank()) {
      throw new IllegalArgumentException("Action handler id is blank");
    }
    if (byId.containsKey(id)) {
      throw new IllegalStateException(
          "Action already registered: '" + id + "' "
              + "(existing=" + byId.get(id).getClass().getName()
              + ", incoming=" + handler.getClass().getName() + ")");
    }
    byId.put(id, handler);
  }

  /**
   * Returns the handler for {@code id}, or empty when unregistered.
   *
   * @param id action id to look up
   * @return matching handler, or empty when no handler is registered
   */
  public Optional<ActionHandler> find(String id) {
    if (id == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(byId.get(id));
  }

  /**
   * Returns the handler for {@code id} or throws with the historical executor error message.
   *
   * @param id action id to look up
   * @return matching handler
   */
  public ActionHandler require(String id) {
    return find(id).orElseThrow(() -> new RuntimeException("Unknown action: " + id));
  }

  /**
   * Returns true when an action id is registered.
   *
   * @param id action id to check
   * @return whether the id is registered
   */
  public boolean contains(String id) {
    return id != null && byId.containsKey(id);
  }

  /**
   * Returns registered handlers in registration order.
   *
   * @return immutable view of registered handlers
   */
  public Collection<ActionHandler> all() {
    return Collections.unmodifiableCollection(byId.values());
  }

  /**
   * Returns the number of registered handlers.
   *
   * @return handler count
   */
  public int size() {
    return byId.size();
  }

  /**
   * Returns a registry preloaded with the standard built-in gameflow actions.
   *
   * @return registry containing standard runtime actions
   */
  public static ActionRegistry withBuiltins() {
    ActionRegistry registry = new ActionRegistry();
    BuiltinActionHandlers.registerAll(registry);
    return registry;
  }
}
