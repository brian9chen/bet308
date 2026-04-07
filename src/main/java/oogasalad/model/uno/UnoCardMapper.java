package oogasalad.model.uno;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import oogasalad.model.data.Card;
import oogasalad.model.uno.card.CardEffect;
import oogasalad.model.uno.card.CardEffectIds;
import oogasalad.model.uno.card.UNOCard;

/** Bridges transport {@link Card} to domain {@link UNOCard} for read-only views. */
public final class UnoCardMapper {

  public static final String ATTR_UNO_TYPE_ID = "unoTypeId";
  public static final String ATTR_UNO_EFFECT = "unoEffect";
  public static final String ATTR_UNO_EFFECT_PAYLOAD = "unoEffectPayload";

  private UnoCardMapper() {}

  public static UNOCard toUno(Card c) {
    String typeId = stringAttr(c, ATTR_UNO_TYPE_ID, c.getId());
    String effectStr = stringAttr(c, ATTR_UNO_EFFECT, null);
    if (effectStr != null && effectStr.isBlank()) {
      effectStr = null;
    }
    List<Object> payload = listPayload(c.getAttribute(ATTR_UNO_EFFECT_PAYLOAD));
    CardEffect effect = CardEffectIds.resolve(effectStr, payload);
    return new UNOCard(
        typeId,
        c.getId(),
        c.getSuit().toLowerCase(Locale.ROOT),
        parseRank(c.getRank()),
        effect,
        payload);
  }

  private static String stringAttr(Card c, String key, String defaultVal) {
    if (!c.hasAttribute(key)) {
      return defaultVal;
    }
    Object v = c.getAttribute(key);
    if (v == null) {
      return defaultVal;
    }
    return String.valueOf(v);
  }

  private static List<Object> listPayload(Object raw) {
    if (raw == null) {
      return List.of();
    }
    if (raw instanceof List<?> list) {
      List<Object> out = new ArrayList<>(list.size());
      for (Object o : list) {
        out.add(o);
      }
      return List.copyOf(out);
    }
    return List.of(raw);
  }

  private static Integer parseRank(String rank) {
    if (rank == null || rank.isBlank()) {
      return null;
    }
    try {
      return Integer.parseInt(rank.trim());
    } catch (NumberFormatException e) {
      return null;
    }
  }
}
