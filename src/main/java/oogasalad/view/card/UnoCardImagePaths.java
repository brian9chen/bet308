package oogasalad.view.card;

import java.util.Locale;
import oogasalad.model.data.Card;
import oogasalad.model.uno.UnoCardMapper;

/**
 * Maps UNO {@link Card} archetypes to PNGs under {@value #RESOURCE_DIR}, populated from
 * {@code data/images/standarduno} at build time. Filenames match {@link UnoCardMapper#ATTR_UNO_TYPE_ID}
 * (e.g. {@code red_0.png}, {@code wild_draw4.png}).
 */
public final class UnoCardImagePaths {

  public static final String RESOURCE_DIR = "/images/standarduno/";

  private UnoCardImagePaths() {}

  /** Shared card back for UNO hands. */
  public static String faceDownImagePath() {
    return RESOURCE_DIR + "back.png";
  }

  /**
   * Face image path for a UNO card. Uses {@link UnoCardMapper#ATTR_UNO_TYPE_ID} when set; otherwise
   * the segment before {@code __} in the physical card id.
   */
  public static String faceImagePathFor(Card card) {
    String base = archetypeBaseName(card);
    return RESOURCE_DIR + base.toLowerCase(Locale.ROOT) + ".png";
  }

  static String archetypeBaseName(Card card) {
    if (card.hasAttribute(UnoCardMapper.ATTR_UNO_TYPE_ID)) {
      Object v = card.getAttribute(UnoCardMapper.ATTR_UNO_TYPE_ID);
      return v != null ? String.valueOf(v) : stripSerialSuffix(card.getId());
    }
    return stripSerialSuffix(card.getId());
  }

  private static String stripSerialSuffix(String physicalId) {
    int sep = physicalId.indexOf("__");
    return sep > 0 ? physicalId.substring(0, sep) : physicalId;
  }
}
