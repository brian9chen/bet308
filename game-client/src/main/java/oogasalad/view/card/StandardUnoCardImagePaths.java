package oogasalad.view.card;

import java.util.Locale;
import java.util.Set;
import oogasalad.model.data.Card;

/**
 * Maps UNO {@link Card} suit/rank to JPEG filenames under {@link #RESOURCE_DIR} (from
 * data/images/standarduno via pom.xml resources).
 *
 * <p>Asset naming mostly follows {@code {Color}_{part}.jpg}; red reverse uses {@code RED_Reverse.jpg}.
 *
 * @author Lydia Jung
 */
public final class StandardUnoCardImagePaths {

  public static final String RESOURCE_DIR = "/images/standarduno/";

  private static final Set<String> UNO_SUITS = Set.of("Red", "Yellow", "Green", "Blue", "Wild");

  private StandardUnoCardImagePaths() {}

  /**
   * @return classpath path to the face image, or {@code null} if this card is not a UNO deck card
   *     we can map to bundled art
   */
  public static String faceImagePathIfApplicable(Card card) {
    String suit = card.getSuit();
    String rank = card.getRank();
    if (suit == null || rank == null) {
      return null;
    }
    String suitKey = capitalizeSuit(suit);
    if (!UNO_SUITS.contains(suitKey)) {
      return null;
    }
    if ("Wild".equals(suitKey)) {
      if (rank.equalsIgnoreCase("Wild")) {
        return RESOURCE_DIR + "Wild.jpg";
      }
      if (rank.equalsIgnoreCase("WildDrawFour")) {
        return RESOURCE_DIR + "Wild_Draw_4.jpg";
      }
      return null;
    }
    String fileName = coloredFaceFileName(suitKey, rank);
    if (fileName == null) {
      return null;
    }
    return RESOURCE_DIR + fileName;
  }

  /** Classpath path for the UNO card back image. */
  public static String faceDownImagePath() {
    return RESOURCE_DIR + "UNO_back.jpg";
  }

  /** @return true when the card suit belongs to the UNO deck */
  public static boolean isUnoCard(Card card) {
    if (card == null || card.getSuit() == null) {
      return false;
    }
    return UNO_SUITS.contains(capitalizeSuit(card.getSuit()));
  }

  private static String capitalizeSuit(String suit) {
    if (suit.isEmpty()) {
      return suit;
    }
    return suit.substring(0, 1).toUpperCase(Locale.ROOT)
        + suit.substring(1).toLowerCase(Locale.ROOT);
  }

  private static String coloredFaceFileName(String color, String rank) {
    if (rank.length() == 1 && rank.charAt(0) >= '0' && rank.charAt(0) <= '9') {
      return color + "_" + rank + ".jpg";
    }
    if (rank.equalsIgnoreCase("Skip")) {
      return color + "_Skip.jpg";
    }
    if (rank.equalsIgnoreCase("Reverse")) {
      if ("Red".equals(color)) {
        return "RED_Reverse.jpg";
      }
      return color + "_Reverse.jpg";
    }
    if (rank.equalsIgnoreCase("DrawTwo")) {
      return color + "_Draw_2.jpg";
    }
    return null;
  }
}
