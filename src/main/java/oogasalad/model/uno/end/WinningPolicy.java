package oogasalad.model.uno.end;

import java.util.Optional;

/** Chooses the winning player id when the game ends. */
@FunctionalInterface
public interface WinningPolicy {

  Optional<String> winner(UnoReadOnlyView view);
}
