package oogasalad.model.uno.card;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import oogasalad.model.rules.GameTable;
import oogasalad.model.uno.player.PlayersManager;
import oogasalad.model.uno.turn.TurnManager;

/**
 * Services and payload passed into {@link CardEffect#apply(EffectContext)}.
 *
 * @param turnManager    seat order and advance
 * @param playersManager tags and hand coordination
 * @param table          shared {@link GameTable} port (or UNO adapter)
 * @param actingPlayerId player who played the card, if applicable
 * @param effectPayload  parameters from {@link oogasalad.model.uno.config.CardType#effectPayload()}
 */
public record EffectContext(
    TurnManager turnManager,
    PlayersManager playersManager,
    GameTable table,
    Optional<String> actingPlayerId,
    List<Object> effectPayload) {

  public EffectContext {
    Objects.requireNonNull(turnManager, "turnManager");
    Objects.requireNonNull(playersManager, "playersManager");
    Objects.requireNonNull(table, "table");
    actingPlayerId = actingPlayerId != null ? actingPlayerId : Optional.empty();
    effectPayload = effectPayload != null ? List.copyOf(effectPayload) : List.of();
  }
}
