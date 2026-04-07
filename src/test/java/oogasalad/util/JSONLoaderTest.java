package oogasalad.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonSyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import oogasalad.model.config.CardConfig;
import oogasalad.model.config.GameConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * File I/O and Gson binding for {@link JSONLoader} (ZOMBIES: happy, sad, boundary).
 *
 * <p>Uses temp files so tests do not depend on {@code user.dir} or bundled {@code data/}.
 *
 * <p>Engine bootstrap from the same JSON is covered by
 * {@link oogasalad.model.config.GameFactoryTest}; in-memory {@link CardConfig} construction is covered
 * by {@link oogasalad.model.config.CardConfigTest}.
 *
 * @author Ashley Ruan
 */
class JSONLoaderTest {

  private final JSONLoader loader = new JSONLoader();

  @Test
  void happy_loadParsesGameConfigFromFilesystem(@TempDir Path dir) throws Exception {
    Path json = dir.resolve("game.json");
    Files.writeString(
        json,
        """
        {
          "gameType": "blackjack",
          "gameId": "test-id",
          "blackjack": {
            "deckSource": "cards.json",
            "numberOfDecks": 2,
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
        """,
        StandardCharsets.UTF_8);

    GameConfig config = loader.load(json.toString(), GameConfig.class);

    assertNotNull(config);
    assertEquals("blackjack", config.gameType());
    assertEquals("test-id", config.gameId());
    assertNotNull(config.blackjack());
    assertEquals(2, config.blackjack().numberOfDecks());
    assertEquals(5, config.blackjack().tableMinBet());
    assertEquals(100, config.blackjack().tableMaxBet());
  }

  @Test
  void happy_loadParsesCardConfigFromFilesystem(@TempDir Path dir) throws Exception {
    Path json = dir.resolve("cards.json");
    Files.writeString(
        json,
        """
        {
          "deckName": "Tiny",
          "cards": [
            { "suit": "Hearts", "rank": "Ace" },
            { "suit": "Spades", "rank": "King" }
          ]
        }
        """,
        StandardCharsets.UTF_8);

    CardConfig config = loader.load(json.toString(), CardConfig.class);

    assertNotNull(config);
    assertEquals("Tiny", config.deckName());
    assertEquals(2, config.cards().size());
    assertEquals("Hearts", config.cards().get(0).suit());
    assertEquals("Ace", config.cards().get(0).rank());
  }

  @Test
  void sad_missingFile_throwsIllegalArgumentException() {
    IllegalArgumentException ex =
        assertThrows(
            IllegalArgumentException.class,
            () -> loader.load("/nonexistent/path/that/does/not/exist/game.json", GameConfig.class));

    assertTrue(ex.getMessage().contains("not found") || ex.getMessage().contains("JSON"));
  }

  @Test
  void sad_malformedJson_throwsJsonSyntaxException(@TempDir Path dir) throws Exception {
    Path json = dir.resolve("bad.json");
    Files.writeString(json, "{ not json", StandardCharsets.UTF_8);

    assertThrows(JsonSyntaxException.class, () -> loader.load(json.toString(), GameConfig.class));
  }

  @Test
  void boundary_emptyObject_loadsWithoutThrowing(@TempDir Path dir) throws Exception {
    Path json = dir.resolve("empty.json");
    Files.writeString(json, "{}", StandardCharsets.UTF_8);

    GameConfig config = loader.load(json.toString(), GameConfig.class);

    assertNotNull(config);
    assertEquals(null, config.blackjack());
  }

  @Test
  void exceptions_nullPath_throwsNullPointerException() {
    assertThrows(NullPointerException.class, () -> loader.load(null, GameConfig.class));
  }

  @Test
  void exceptions_nullClass_throwsNullPointerException(@TempDir Path dir) throws Exception {
    Path json = dir.resolve("x.json");
    Files.writeString(json, "{}", StandardCharsets.UTF_8);

    assertThrows(NullPointerException.class, () -> loader.load(json.toString(), null));
  }
}
