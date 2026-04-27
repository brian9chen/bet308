package oogasalad.net;

/**
 * Maps UI {@link java.util.ResourceBundle} base names to the ISO codes accepted by the server
 * {@code PATCH /me} endpoint. Must stay aligned with {@link oogasalad.view.screens.SplashScreen}
 * language options ({@code i18n.English}, {@code i18n.Spanish}).
 *
 * @author Andrew Li
 */
public final class LanguageCodes {

  private static final String EN_BUNDLE = "i18n.English";
  private static final String ES_BUNDLE = "i18n.Spanish";

  private LanguageCodes() {
  }

  /** Returns {@code en} or {@code es}, or {@code en} if unknown. */
  public static String fromBundleName(String bundleBaseName) {
    if (bundleBaseName == null) {
      return "en";
    }
    if (ES_BUNDLE.equals(bundleBaseName)) {
      return "es";
    }
    return "en";
  }

  /** Inverse of {@link #fromBundleName(String)}: returns the ResourceBundle base for a code. */
  public static String bundleNameForCode(String code) {
    if ("es".equalsIgnoreCase(code)) {
      return ES_BUNDLE;
    }
    return EN_BUNDLE;
  }
}
