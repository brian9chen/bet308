package oogasalad.view.card;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import oogasalad.model.data.Card;
import oogasalad.model.uno.UnoCardMapper;

/**
 * Maps UNO {@link Card} archetypes to images under {@value #RESOURCE_DIR}, populated from
 * {@code data/images/standarduno} at build time. The bundled pack uses PascalCase stems and
 * {@code .jpg} (e.g. {@code Red_Skip.jpg}); {@link #faceImagePathCandidatesFor(Card)} tries those
 * names plus a lowercase {@code .png} fallback for custom art.
 */
public final class UnoCardImagePaths {

  public static final String RESOURCE_DIR = "/images/standarduno/";

  private static final List<String> IMAGE_EXTENSIONS = List.of("png", "jpg", "jpeg");

  private UnoCardImagePaths() {}

  /** First classpath path tried for the card back (prefer explicit list from {@link #faceDownImagePathCandidates()}). */
  public static String faceDownImagePath() {
    return RESOURCE_DIR + "back.png";
  }

  /** Ordered classpath paths for the UNO card back; first existing resource wins. */
  public static List<String> faceDownImagePathCandidates() {
    return List.of(
        RESOURCE_DIR + "back.png",
        RESOURCE_DIR + "uno_back.jpg",
        RESOURCE_DIR + "back.jpg");
  }

  /**
   * Legacy single path (lowercase {@code .png}); prefer {@link #faceImagePathCandidatesFor(Card)} for loading.
   */
  public static String faceImagePathFor(Card card) {
    String base = archetypeBaseName(card);
    return RESOURCE_DIR + base.toLowerCase(Locale.ROOT) + ".png";
  }

  /**
   * Classpath paths to try for the face image, in order, until one loads (PNG/JPEG). Maps
   * {@link UnoCardMapper#ATTR_UNO_TYPE_ID} to the standard asset naming convention.
   */
  public static List<String> faceImagePathCandidatesFor(Card card) {
    String typeId = archetypeBaseName(card);
    List<String> bases = assetBaseNamesForUnoTypeId(typeId);
    if (bases.isEmpty()) {
      bases = List.of(typeId.toLowerCase(Locale.ROOT).replace(' ', '_'));
    }
    List<String> out = new ArrayList<>(bases.size() * IMAGE_EXTENSIONS.size());
    for (String base : bases) {
      for (String ext : IMAGE_EXTENSIONS) {
        out.add(RESOURCE_DIR + base + "." + ext);
      }
    }
    return out;
  }

  /**
   * Stems (no extension) for art files matching {@code unoTypeId}, e.g. {@code red_skip} →
   * {@code Red_Skip}; {@code red_reverse} tries {@code RED_Reverse} then {@code Red_Reverse} to match
   * common packs.
   */
  public static List<String> assetBaseNamesForUnoTypeId(String typeId) {
    if (typeId == null || typeId.isBlank()) {
      return List.of();
    }
    String t = typeId.trim().toLowerCase(Locale.ROOT);
    if ("wild_draw4".equals(t)) {
      return List.of("Wild_Draw_4");
    }
    if ("wild_plain".equals(t) || t.startsWith("wild_")) {
      return List.of("Wild");
    }
    if (t.startsWith("red_")) {
      return colorAssetBases("Red", t.substring(4));
    }
    if (t.startsWith("blue_")) {
      return colorAssetBases("Blue", t.substring(5));
    }
    if (t.startsWith("green_")) {
      return colorAssetBases("Green", t.substring(6));
    }
    if (t.startsWith("yellow_")) {
      return colorAssetBases("Yellow", t.substring(7));
    }
    return List.of();
  }

  private static List<String> colorAssetBases(String colorPrefix, String suffix) {
    String s = suffix.toLowerCase(Locale.ROOT);
    if (s.matches("[0-9]+")) {
      return List.of(colorPrefix + "_" + s);
    }
    if ("skip".equals(s)) {
      return List.of(colorPrefix + "_Skip");
    }
    if ("reverse".equals(s)) {
      if ("Red".equals(colorPrefix)) {
        return List.of("RED_Reverse", "Red_Reverse");
      }
      return List.of(colorPrefix + "_Reverse");
    }
    if ("draw2".equals(s)) {
      return List.of(colorPrefix + "_Draw_2");
    }
    return List.of();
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
