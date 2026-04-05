package oogasalad.model.uno.action;

import java.util.Objects;

/**
 * Declarative UNO action rule bound to runtime evaluation (e.g. {@code PLAY_CARD}).
 *
 * @param id        stable id such as {@code PLAY_CARD}
 * @param condition legality predicate
 */
public record UnoAction(String id, Condition condition) {

  public UnoAction {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(condition, "condition");
  }
}
