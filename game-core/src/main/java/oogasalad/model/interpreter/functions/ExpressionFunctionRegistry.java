package oogasalad.model.interpreter.functions;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Registry for expression-language functions and their aliases.
 *
 * @author Allen Yao
 */
public final class ExpressionFunctionRegistry {

  private final Map<String, ExpressionFunction> byName = new LinkedHashMap<>();

  /**
   * Registers a function under its id and aliases.
   *
   * @param function function to register
   */
  public void register(ExpressionFunction function) {
    Objects.requireNonNull(function, "function");
    registerName(function.id(), function);
    for (String alias : function.aliases()) {
      registerName(alias, function);
    }
  }

  private void registerName(String name, ExpressionFunction function) {
    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException("Expression function name is blank");
    }
    if (byName.containsKey(name)) {
      throw new IllegalStateException(
          "Expression function already registered: '" + name + "' "
              + "(existing=" + byName.get(name).getClass().getName()
              + ", incoming=" + function.getClass().getName() + ")");
    }
    byName.put(name, function);
  }

  /**
   * Finds a function by id or alias.
   *
   * @param name function name
   * @return matching function, or empty when unknown
   */
  public Optional<ExpressionFunction> find(String name) {
    if (name == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(byName.get(name));
  }

  /**
   * Returns the function for {@code name} or throws with the historical evaluator message.
   *
   * @param name function name
   * @return matching function
   */
  public ExpressionFunction require(String name) {
    return find(name).orElseThrow(() -> new RuntimeException("Unknown function: " + name));
  }

  /**
   * Returns whether a function id or alias is registered.
   *
   * @param name function name
   * @return true when registered
   */
  public boolean contains(String name) {
    return name != null && byName.containsKey(name);
  }

  /**
   * Returns functions keyed by every registered name, including aliases.
   *
   * @return immutable collection of registered name entries
   */
  public Collection<ExpressionFunction> all() {
    return Collections.unmodifiableCollection(byName.values());
  }

  /**
   * Returns the number of registered names, including aliases.
   *
   * @return registered name count
   */
  public int size() {
    return byName.size();
  }

  /**
   * Creates a registry containing the standard expression functions.
   *
   * @return registry with built-in functions
   */
  public static ExpressionFunctionRegistry withBuiltins() {
    ExpressionFunctionRegistry registry = new ExpressionFunctionRegistry();
    BuiltinExpressionFunctions.registerAll(registry);
    return registry;
  }
}
