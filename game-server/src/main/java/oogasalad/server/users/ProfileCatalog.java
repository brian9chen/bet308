package oogasalad.server.users;

import java.util.Set;

/**
 * Static catalog of values accepted for profile fields. Avatars are preset (we only store the id),
 * so the server refuses to persist unknown ids; the same holds for language codes. Keeping the
 * allowed sets here lets both validation and tests share a single source of truth.
 */
public final class ProfileCatalog {

  public static final String DEFAULT_LANGUAGE = "en";
  public static final String DEFAULT_AVATAR_ID = "default";

  public static final Set<String> SUPPORTED_LANGUAGES =
      Set.of("en", "es", "fr", "de", "zh", "ja");

  public static final Set<String> AVATAR_IDS =
      Set.of("default", "fox", "owl", "panda", "robot", "cat");

  private ProfileCatalog() {
  }

  public static boolean isLanguageSupported(String code) {
    return code != null && SUPPORTED_LANGUAGES.contains(code);
  }

  public static boolean isAvatar(String id) {
    return id != null && AVATAR_IDS.contains(id);
  }
}
