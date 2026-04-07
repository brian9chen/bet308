package oogasalad.model.uno.player;

import java.util.Optional;
import oogasalad.model.uno.card.CardEffect;

/**
 * UNO-specific player view; hand storage may live on {@link oogasalad.model.rules.GameTable} until
 * unified.
 *
 * @param playerId   seat id
 * @param pendingTag effect deferred to start of turn / next player
 */
public record UNOPlayer(String playerId, Optional<CardEffect> pendingTag) {

  public UNOPlayer {
    pendingTag = pendingTag != null ? pendingTag : Optional.empty();
  }

  public static UNOPlayer withoutTag(String playerId) {
    return new UNOPlayer(playerId, Optional.empty());
  }

  public UNOPlayer withTag(CardEffect tag) {
    return new UNOPlayer(playerId, Optional.ofNullable(tag));
  }
}
