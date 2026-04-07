package oogasalad.model.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import oogasalad.model.engine.GameEngine;
import oogasalad.model.rules.GamePhase;
import oogasalad.util.JSONLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@link GameFactory} integration: JSON on disk → {@link oogasalad.model.engine.GameEngine} state.
 *
 * <p>Raw load/parse errors and Gson edge cases belong in {@link JSONLoader}; exercised by
 * {@link oogasalad.util.JSONLoaderTest}. This suite asserts factory and engine outcomes only.
 *
 * @author Ashley Ruan
 */
class GameFactoryTest {

  @Test
  void happy_createBlackjackEngine_loadsJsonAndStartsInBettingWithShoe(@TempDir Path dir)
      throws Exception {
    Path cardsPath = dir.resolve("cards.json");
    Files.writeString(
        cardsPath,
        """
        {
          "deckName": "TestDeck",
          "cards": [
            { "suit": "Hearts", "rank": "Ace" },
            { "suit": "Hearts", "rank": "2" },
            { "suit": "Clubs", "rank": "King" }
          ]
        }
        """,
        StandardCharsets.UTF_8);

    Path gamePath = dir.resolve("blackjack.json");
    String deckSourceEscaped = cardsPath.toString().replace("\\", "\\\\");
    Files.writeString(
        gamePath,
        """
        {
          "gameType": "blackjack",
          "gameId": "factory-test",
          "blackjack": {
            "deckSource": "%s",
            "numberOfDecks": 1,
            "tableMinBet": 5,
            "tableMaxBet": 100,
            "dealerStandsOn": "HARD17",
            "payoutRatios": {
              "win": { "numerator": 1, "denominator": 1 },
              "blackjack": { "numerator": 3, "denominator": 2 }
            },
            "rankValues": {
              "Ace": [1, 11],
              "2": [2],
              "King": [10]
            },
            "bustThreshold": 21,
            "naturalHandCardCount": 2,
            "initialDealPasses": 2,
            "doubleDownHandSize": 2,
            "doubleDownStakeMultiplier": 2
          }
        }
        """
            .formatted(deckSourceEscaped),
        StandardCharsets.UTF_8);

    GameFactory factory = new GameFactory(new JSONLoader());
    GameEngine engine =
        factory.createBlackjackEngine(gamePath.toString(), List.of("P1"), 500);

    assertEquals("factory-test", engine.rules().gameId());
    assertEquals(GamePhase.BETTING, engine.getState().phase());
    assertEquals(3, engine.getState().shoe().size());
    assertEquals(500, engine.getState().balance("P1"));
  }

  @Test
  void sad_missingBlackjackSection_throwsIllegalArgumentException(@TempDir Path dir)
      throws Exception {
    Path gamePath = dir.resolve("bad.json");
    Files.writeString(
        gamePath,
        """
        { "gameType": "blackjack", "gameId": "x" }
        """,
        StandardCharsets.UTF_8);

    GameFactory factory = new GameFactory(new JSONLoader());

    IllegalArgumentException ex =
        assertThrows(
            IllegalArgumentException.class,
            () -> factory.createBlackjackEngine(gamePath.toString(), List.of("P1"), 100));

    assertTrue(ex.getMessage().contains("blackjack"));
  }

  @Test
  void sad_emptyCardList_throwsIllegalArgumentException(@TempDir Path dir) throws Exception {
    Path cardsPath = dir.resolve("empty_cards.json");
    Files.writeString(
        cardsPath,
        """
        { "deckName": "Empty", "cards": [] }
        """,
        StandardCharsets.UTF_8);

    Path gamePath = dir.resolve("game.json");
    String deckSourceEscaped = cardsPath.toString().replace("\\", "\\\\");
    Files.writeString(
        gamePath,
        """
        {
          "gameType": "blackjack",
          "gameId": "x",
          "blackjack": {
            "deckSource": "%s",
            "numberOfDecks": 1,
            "tableMinBet": 5,
            "tableMaxBet": 100,
            "dealerStandsOn": "HARD17",
            "payoutRatios": {
              "win": { "numerator": 1, "denominator": 1 },
              "blackjack": { "numerator": 3, "denominator": 2 }
            },
            "rankValues": { "Ace": [1, 11] },
            "bustThreshold": 21,
            "naturalHandCardCount": 2,
            "initialDealPasses": 2,
            "doubleDownHandSize": 2,
            "doubleDownStakeMultiplier": 2
          }
        }
        """
            .formatted(deckSourceEscaped),
        StandardCharsets.UTF_8);

    GameFactory factory = new GameFactory(new JSONLoader());

    assertThrows(
        IllegalArgumentException.class,
        () -> factory.createBlackjackEngine(gamePath.toString(), List.of("P1"), 100));
  }

  @Test
  void boundary_numberOfDecksMultipliesShoeSize(@TempDir Path dir) throws Exception {
    Path cardsPath = dir.resolve("cards.json");
    Files.writeString(
        cardsPath,
        """
        {
          "deckName": "Tiny",
          "cards": [
            { "suit": "H", "rank": "A" }
          ]
        }
        """,
        StandardCharsets.UTF_8);

    Path gamePath = dir.resolve("game.json");
    String deckSourceEscaped = cardsPath.toString().replace("\\", "\\\\");
    Files.writeString(
        gamePath,
        """
        {
          "gameType": "blackjack",
          "gameId": "multi",
          "blackjack": {
            "deckSource": "%s",
            "numberOfDecks": 4,
            "tableMinBet": 1,
            "tableMaxBet": 10,
            "dealerStandsOn": "HARD17",
            "payoutRatios": {
              "win": { "numerator": 1, "denominator": 1 },
              "blackjack": { "numerator": 3, "denominator": 2 }
            },
            "rankValues": { "A": [1, 11] },
            "bustThreshold": 21,
            "naturalHandCardCount": 2,
            "initialDealPasses": 2,
            "doubleDownHandSize": 2,
            "doubleDownStakeMultiplier": 2
          }
        }
        """
            .formatted(deckSourceEscaped),
        StandardCharsets.UTF_8);

    GameFactory factory = new GameFactory(new JSONLoader());
    GameEngine engine =
        factory.createBlackjackEngine(gamePath.toString(), List.of("P1"), 100);

    assertEquals(4, engine.getState().shoe().size());
  }

  @Test
  void zero_startingBalance_zeroChips(@TempDir Path dir) throws Exception {
    Path cardsPath = dir.resolve("cards.json");
    Files.writeString(
        cardsPath,
        """
        {
          "deckName": "Tiny",
          "cards": [
            { "suit": "H", "rank": "A" },
            { "suit": "H", "rank": "2" }
          ]
        }
        """,
        StandardCharsets.UTF_8);

    Path gamePath = dir.resolve("game.json");
    String deckSourceEscaped = cardsPath.toString().replace("\\", "\\\\");
    Files.writeString(
        gamePath,
        """
        {
          "gameType": "blackjack",
          "gameId": "z",
          "blackjack": {
            "deckSource": "%s",
            "numberOfDecks": 1,
            "tableMinBet": 1,
            "tableMaxBet": 10,
            "dealerStandsOn": "HARD17",
            "payoutRatios": {
              "win": { "numerator": 1, "denominator": 1 },
              "blackjack": { "numerator": 3, "denominator": 2 }
            },
            "rankValues": { "A": [1, 11], "2": [2] },
            "bustThreshold": 21,
            "naturalHandCardCount": 2,
            "initialDealPasses": 2,
            "doubleDownHandSize": 2,
            "doubleDownStakeMultiplier": 2
          }
        }
        """
            .formatted(deckSourceEscaped),
        StandardCharsets.UTF_8);

    GameFactory factory = new GameFactory(new JSONLoader());
    GameEngine engine =
        factory.createBlackjackEngine(gamePath.toString(), List.of("P1"), 0);

    assertEquals(0, engine.getState().balance("P1"));
  }
}
