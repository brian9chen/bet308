package oogasalad.model.uno.card;

import java.util.Objects;
import java.util.Optional;
import oogasalad.model.rules.GameTable;
import oogasalad.model.uno.player.PlayersManager;
import oogasalad.model.uno.turn.TurnManager;

/**
 * Services passed into {@link CardEffect#apply(EffectContext)}; expand as UNO rules solidify.
 *
 * @param turnManager    seat order and advance
 * @param playersManager tags and hand coordination
 * @param table          shared {@link GameTable} port (or UNO adapter)
 * @param actingPlayerId player who played the card, if applicable
 */
public record EffectContext(
    TurnManager turnManager,
    PlayersManager playersManager,
    GameTable table,
    Optional<String> actingPlayerId) {

  public EffectContext {
    Objects.requireNonNull(turnManager, "turnManager");
    Objects.requireNonNull(playersManager, "playersManager");
    Objects.requireNonNull(table, "table");
    actingPlayerId = actingPlayerId != null ? actingPlayerId : Optional.empty();
  }
}
