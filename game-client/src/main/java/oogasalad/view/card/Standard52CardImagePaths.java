package oogasalad.view.card;

import java.util.Locale;
import oogasalad.model.data.Card;

/**
 * Maps a card id to PNG filenames on the classpath (see RESOURCE_DIR). Files under
 * data/images/standard52 use lowercase names such as ace_of_hearts.png, while runtime card ids
 * are title-cased like Ace_of_Hearts; this class lowercases the id so both line up.
 *
 * @author Brian Chen
 */
public final class Standard52CardImagePaths {

  /**
   * Classpath directory prefix where Maven copies data/images/standard52 (see pom.xml build
   * resources). The literal value is a slash-led path ending in standard52/.
   */
  public static final String RESOURCE_DIR = "/images/standard52/";

  private Standard52CardImagePaths() {}

  /**
   * Resource path for the face-up PNG of a card, e.g. /images/standard52/10_of_hearts.png.
   *
   * @param card card whose id matches an asset base name; matching is case-insensitive after
   *             lowercasing
   * @return path string suitable for Class.getResource(...)
   */
  public static String faceImagePathFor(Card card) {
    return RESOURCE_DIR + card.getId().toLowerCase(Locale.ROOT) + ".png";
  }

  /** Classpath path for the shared card back image. */
  public static String faceDownImagePath() {
    return RESOURCE_DIR + "back.png";
  }
}
