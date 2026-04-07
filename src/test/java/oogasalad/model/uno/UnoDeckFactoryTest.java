package oogasalad.model.uno;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import java.util.List;
import oogasalad.model.data.Card;
import oogasalad.model.uno.config.CardDef;
import oogasalad.model.uno.config.CardType;
import org.junit.jupiter.api.Test;

/**
 * @author Ashley Ruan
 */
class UnoDeckFactoryTest {

  @Test
  void standardDeck_has108Cards() {
    List<Card> cards = UnoDeckFactory.standardDeckCards();
    assertEquals(108, cards.size());
  }

  @Test
  void standardDeck_includesSkipReverseDrawWildCounts() {
    List<Card> cards = UnoDeckFactory.standardDeckCards();
    long skips =
        cards.stream()
            .filter(c -> "SKIP".equals(c.getAttribute(UnoCardMapper.ATTR_UNO_EFFECT)))
            .count();
    long reverses =
        cards.stream()
            .filter(c -> "REVERSE".equals(c.getAttribute(UnoCardMapper.ATTR_UNO_EFFECT)))
            .count();
    long drawTwos =
        cards.stream()
            .filter(
                c ->
                    "DRAW".equals(c.getAttribute(UnoCardMapper.ATTR_UNO_EFFECT))
                        && !"wild".equalsIgnoreCase(c.getSuit()))
            .count();
    long wildDraw4 =
        cards.stream()
            .filter(
                c ->
                    "wild".equalsIgnoreCase(c.getSuit())
                        && "DRAW".equals(c.getAttribute(UnoCardMapper.ATTR_UNO_EFFECT)))
            .count();
    assertEquals(8, skips);
    assertEquals(8, reverses);
    assertEquals(8, drawTwos);
    assertEquals(4, wildDraw4);
    long wildPlain =
        cards.stream()
            .filter(
                c ->
                    "wild".equalsIgnoreCase(c.getSuit())
                        && c.getAttribute(UnoCardMapper.ATTR_UNO_EFFECT) == null)
            .count();
    assertEquals(4, wildPlain);
  }

  @Test
  void cardsFromDefinitions_stampsEffectAttributes() {
    List<CardDef> defs =
        List.of(
            new CardDef(new CardType("test_skip", "red", null, "SKIP", List.of()), 1));
    List<Card> out = UnoDeckFactory.cardsFromDefinitions(defs);
    assertEquals(1, out.size());
    Card c = out.get(0);
    assertEquals("SKIP", c.getAttribute(UnoCardMapper.ATTR_UNO_EFFECT));
    assertNotNull(UnoCardMapper.toUno(c).effect().orElse(null));
  }
}
