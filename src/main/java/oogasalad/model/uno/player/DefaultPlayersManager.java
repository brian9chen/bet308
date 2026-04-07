package oogasalad.model.uno.player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import oogasalad.model.uno.card.CardEffect;

/** In-memory tags per seat id for UNO pending effects (draw stacks, etc.). */
public final class DefaultPlayersManager implements PlayersManager {

  private final Set<String> seatIds;
  private final Map<String, CardEffect> tags = new HashMap<>();

  public DefaultPlayersManager(List<String> seatIds) {
    this.seatIds = Set.copyOf(Objects.requireNonNull(seatIds, "seatIds"));
  }

  @Override
  public Optional<UNOPlayer> getPlayer(String playerId) {
    if (!seatIds.contains(playerId)) {
      return Optional.empty();
    }
    CardEffect tag = tags.get(playerId);
    return Optional.of(
        tag != null ? new UNOPlayer(playerId, Optional.of(tag)) : UNOPlayer.withoutTag(playerId));
  }

  @Override
  public void setTag(String playerId, CardEffect tag) {
    requireKnown(playerId);
    tags.put(playerId, Objects.requireNonNull(tag, "tag"));
  }

  @Override
  public void clearTag(String playerId) {
    requireKnown(playerId);
    tags.remove(playerId);
  }

  @Override
  public void transferTag(String fromPlayerId, String toPlayerId) {
    requireKnown(fromPlayerId);
    requireKnown(toPlayerId);
    CardEffect t = tags.remove(fromPlayerId);
    if (t != null) {
      tags.put(toPlayerId, t);
    }
  }

  public Optional<CardEffect> tagFor(String playerId) {
    return Optional.ofNullable(tags.get(playerId));
  }

  /** Clears every pending tag (e.g. new UNO hand). */
  public void clearAllTags() {
    tags.clear();
  }

  private void requireKnown(String playerId) {
    Objects.requireNonNull(playerId, "playerId");
    if (!seatIds.contains(playerId)) {
      throw new IllegalArgumentException("unknown player: " + playerId);
    }
  }
}
