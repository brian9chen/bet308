package oogasalad.model.interpreter.actions;

import java.util.Map;

/**
 * Executes one named authored runtime action.
 *
 * @author Allen Yao
 */
public interface ActionHandler {

  /**
   * @return stable action id used in authored gameflow JSON
   */
  String id();

  /**
   * Applies the action to the supplied runtime context.
   */
  void execute(ActionContext ctx, Map<String, Object> params);
}
