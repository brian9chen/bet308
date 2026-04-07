package oogasalad.model.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link CardConfig}.
 *
 * author Lydia Jung
 */
class CardConfigTest {

  @Test
  void emptyCardList_isValidDeckShape() {
    CardConfig config = new CardConfig("EmptyDeck", List.of());
    assertEquals("EmptyDeck", config.deckName());
    assertTrue(config.cards().isEmpty());
  }

  @Test
  void cardDefinition_retainsRankSuitAndAttributes() {
    CardConfig.CardDefinition def =
        new CardConfig.CardDefinition("h_a", "Hearts", "Ace", Map.of("bonus", 2));
    assertEquals("h_a", def.id());
    assertEquals("Hearts", def.suit());
    assertEquals("Ace", def.rank());
    assertEquals(2, def.attributes().get("bonus"));
  }
}
