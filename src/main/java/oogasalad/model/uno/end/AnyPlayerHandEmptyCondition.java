package oogasalad.model.uno.end;

import java.util.Objects;

/** True when any seat has an empty hand. */
public final class AnyPlayerHandEmptyCondition implements GameEndCondition {

  @Override
  public boolean isGameOver(UnoReadOnlyView view) {
    Objects.requireNonNull(view, "view");
    return view.seatOrder().stream().anyMatch(pid -> view.handSize(pid) == 0);
  }
}
