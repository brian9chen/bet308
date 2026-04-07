package oogasalad.model.uno.end;

import java.util.Objects;
import java.util.Optional;

/** Winner is the player with an empty hand, if unique. */
public final class EmptyHandWinsPolicy implements WinningPolicy {

  @Override
  public Optional<String> winner(UnoReadOnlyView view) {
    Objects.requireNonNull(view, "view");
    return view.seatOrder().stream().filter(pid -> view.handSize(pid) == 0).findFirst();
  }
}
