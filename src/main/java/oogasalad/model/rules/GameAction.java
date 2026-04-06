package oogasalad.model.rules;

import java.util.Objects;
import java.util.Optional;

/**
 * A concrete action request from the UI or a bot.
 *
 * @param type action kind
 * @param playerId logical seat id
 * @param amount optional stake for place bet or double down
 * @param cardId optional card id for play card
 * @author Michael Lei
 */
public record GameAction(
    ActionType type, String playerId, Optional<Integer> amount, Optional<String> cardId) {

  public GameAction {
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(playerId, "playerId");
    Objects.requireNonNull(amount, "amount");
    Objects.requireNonNull(cardId, "cardId");
  }

  public static GameAction of(ActionType type, String playerId) {
    return new GameAction(type, playerId, Optional.empty(), Optional.empty());
  }

  public static GameAction bet(String playerId, int stake) {
    return new GameAction(
        ActionType.PLACE_BET, playerId, Optional.of(stake), Optional.empty());
  }

  public static GameAction raise(String playerId, int raiseToAmount) {
    return new GameAction(
        ActionType.RAISE, playerId, Optional.of(raiseToAmount), Optional.empty());
  }

  public static GameAction playCard(String playerId, String playedCardId) {
    return new GameAction(
        ActionType.PLAY_CARD, playerId, Optional.empty(), Optional.of(playedCardId));
  }
}
