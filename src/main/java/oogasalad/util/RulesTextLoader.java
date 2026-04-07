package oogasalad.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import java.util.ResourceBundle;

/**
 * @author Lydia Jung
 */
public final class RulesTextLoader {

  public static final String UI_BUNDLE_LOCALE_TAG_KEY = "app.localeTag";

  private final Path baseDir;

  public static Locale localeFromUiBundle(ResourceBundle uiText) {
    Objects.requireNonNull(uiText, "uiText");
    if (uiText.containsKey(UI_BUNDLE_LOCALE_TAG_KEY)) {
      String tag = uiText.getString(UI_BUNDLE_LOCALE_TAG_KEY).trim();
      if (!tag.isEmpty()) {
        Locale parsed = Locale.forLanguageTag(tag);
        if (parsed.getLanguage() != null && !parsed.getLanguage().isBlank()) {
          return parsed;
        }
      }
    }
    return Locale.forLanguageTag("en");
  }

  public RulesTextLoader() {
    this(Path.of("data", "rules"));
  }

  public RulesTextLoader(Path baseDir) {
    this.baseDir = Objects.requireNonNull(baseDir, "baseDir");
  }

  public String load(String gameType, Locale locale) {
    Objects.requireNonNull(gameType, "gameType");
    String lang =
        locale != null && locale.getLanguage() != null && !locale.getLanguage().isBlank()
            ? locale.getLanguage()
            : "en";

    String primary = readIfExists(baseDir.resolve(gameType + "_" + lang + ".txt"));
    if (primary != null) {
      return primary;
    }
    if (!"en".equals(lang)) {
      return readIfExists(baseDir.resolve(gameType + "_en.txt"));
    }
    return null;
  }

  private static String readIfExists(Path path) {
    try {
      if (Files.isRegularFile(path)) {
        return Files.readString(path, StandardCharsets.UTF_8);
      }
    } catch (IOException ignored) {
    }
    return null;
  }
}
