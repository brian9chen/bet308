package oogasalad.model.interpreter.functions;

import java.util.List;

/**
 * Executes one named expression-language function.
 *
 * @author Allen Yao
 */
public interface ExpressionFunction {

  /**
   * Returns the primary function name used by authored expressions.
   *
   * @return stable expression function id
   */
  String id();

  /**
   * Returns alternate names that should dispatch to this function.
   *
   * @return alternate function ids
   */
  default List<String> aliases() {
    return List.of();
  }

  /**
   * Evaluates the function against the supplied runtime context.
   *
   * @param ctx expression runtime context
   * @param args evaluated function arguments
   * @return function result
   */
  Object apply(ExpressionFunctionContext ctx, List<Object> args);
}
