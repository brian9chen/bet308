package oogasalad.model.uno.player;

import java.util.Optional;
import oogasalad.model.uno.card.CardEffect;

/** Coordinates UNO players, hands, and pending tag effects between turns. */
public interface PlayersManager {

  Optional<UNOPlayer> getPlayer(String playerId);

  void setTag(String playerId, CardEffect tag);

  void clearTag(String playerId);

  /** Move pending effect from one player to another (e.g. draw stacking). */
  void transferTag(String fromPlayerId, String toPlayerId);
}
