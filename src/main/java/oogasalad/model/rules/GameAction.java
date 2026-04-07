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
 * @param wildChosenColor when playing a UNO wild ({@link ActionType#PLAY_CARD}), the chosen color
 *     ({@code red}, {@code blue}, {@code green}, {@code yellow}); empty for non-wild plays
 * @author Michael Lei
 */
public record GameAction(
    ActionType type,
    String playerId,
    Optional<Integer> amount,
    Optional<String> cardId,
    Optional<String> wildChosenColor) {

  public GameAction {
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(playerId, "playerId");
    Objects.requireNonNull(amount, "amount");
    Objects.requireNonNull(cardId, "cardId");
    Objects.requireNonNull(wildChosenColor, "wildChosenColor");
  }

  public static GameAction of(ActionType type, String playerId) {
    return new GameAction(type, playerId, Optional.empty(), Optional.empty(), Optional.empty());
  }

  public static GameAction bet(String playerId, int stake) {
    return new GameAction(
        ActionType.PLACE_BET, playerId, Optional.of(stake), Optional.empty(), Optional.empty());
  }

  public static GameAction raise(String playerId, int raiseToAmount) {
    return new GameAction(
        ActionType.RAISE, playerId, Optional.of(raiseToAmount), Optional.empty(), Optional.empty());
  }

  /** Plays a non-wild card or any card that does not require declaring a color. */
  public static GameAction playCard(String playerId, String playedCardId) {
    return playCard(playerId, playedCardId, Optional.empty());
  }

  /**
   * @param wildChosenColor required when {@code playedCardId} refers to a wild; must be empty
   *     otherwise
   */
  public static GameAction playCard(
      String playerId, String playedCardId, Optional<String> wildChosenColor) {
    return new GameAction(
        ActionType.PLAY_CARD,
        playerId,
        Optional.empty(),
        Optional.of(playedCardId),
        wildChosenColor);
  }
}
