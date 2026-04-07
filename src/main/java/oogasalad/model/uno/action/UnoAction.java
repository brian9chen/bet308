package oogasalad.model.uno.action;

import java.util.Objects;

/**
 * Declarative UNO action rule bound to runtime evaluation (e.g. {@code PLAY_CARD}).
 *
 * @param id        stable id such as {@code PLAY_CARD}
 * @param condition legality predicate
 * @param effect    state mutation after validation succeeds
 */
public record UnoAction(String id, Condition condition, UnoActionEffect effect) {

  public UnoAction {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(condition, "condition");
    Objects.requireNonNull(effect, "effect");
  }
}
