package oogasalad.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ListResourceBundle;
import java.util.Locale;
import java.util.ResourceBundle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * @author Lydia Jung
 */
class RulesTextLoaderTest {

  @Test
  void load_returnsUtf8ForMatchingLanguage(@TempDir Path dir) throws Exception {
    Path rulesDir = dir.resolve("rules");
    Files.createDirectories(rulesDir);
    Files.writeString(
        rulesDir.resolve("blackjack_fr.txt"),
        "Règles",
        StandardCharsets.UTF_8);

    RulesTextLoader loader = new RulesTextLoader(rulesDir);
    assertEquals("Règles", loader.load("blackjack", Locale.FRENCH));
  }

  @Test
  void load_fallsBackToEnglishWhenLocaleFileMissing(@TempDir Path dir) throws Exception {
    Path rulesDir = dir.resolve("rules");
    Files.createDirectories(rulesDir);
    Files.writeString(
        rulesDir.resolve("poker_en.txt"),
        "English only",
        StandardCharsets.UTF_8);

    RulesTextLoader loader = new RulesTextLoader(rulesDir);
    assertEquals("English only", loader.load("poker", Locale.FRENCH));
  }

  @Test
  void load_returnsNullWhenNoFile(@TempDir Path dir) throws Exception {
    Files.createDirectories(dir.resolve("rules"));
    RulesTextLoader loader = new RulesTextLoader(dir.resolve("rules"));
    assertNull(loader.load("uno", Locale.ENGLISH));
  }

  @Test
  void localeFromUiBundle_spanishBundleYieldsEs() {
    ResourceBundle spanish = ResourceBundle.getBundle("i18n.Spanish");
    assertEquals("es", RulesTextLoader.localeFromUiBundle(spanish).getLanguage());
  }

  @Test
  void localeFromUiBundle_englishBundleYieldsEn() {
    ResourceBundle english = ResourceBundle.getBundle("i18n.English");
    assertEquals("en", RulesTextLoader.localeFromUiBundle(english).getLanguage());
  }

  @Test
  void localeFromUiBundle_withoutLocaleTagDefaultsToEn() {
    ResourceBundle bare =
        new ListResourceBundle() {
          @Override
          protected Object[][] getContents() {
            return new Object[][] {{"x", "y"}};
          }
        };
    assertEquals("en", RulesTextLoader.localeFromUiBundle(bare).getLanguage());
  }

  @Test
  void load_nullLocaleUsesEnglishSuffix(@TempDir Path dir) throws Exception {
    Path rulesDir = dir.resolve("rules");
    Files.createDirectories(rulesDir);
    Files.writeString(rulesDir.resolve("uno_en.txt"), "EN", StandardCharsets.UTF_8);
    RulesTextLoader loader = new RulesTextLoader(rulesDir);
    assertEquals("EN", loader.load("uno", null));
  }

  @Test
  void load_nullGameTypeThrows() {
    assertThrows(
        NullPointerException.class,
        () -> new RulesTextLoader(Path.of("data", "rules")).load(null, Locale.ENGLISH));
  }

  @Test
  void localeFromUiBundle_nullBundleThrows() {
    assertThrows(NullPointerException.class, () -> RulesTextLoader.localeFromUiBundle(null));
  }

  @Test
  void localeFromUiBundle_trimsLocaleTag(@TempDir Path dir) throws Exception {
    Path rulesDir = dir.resolve("rules");
    Files.createDirectories(rulesDir);
    Files.writeString(rulesDir.resolve("g_es.txt"), "S", StandardCharsets.UTF_8);
    ResourceBundle b =
        new ListResourceBundle() {
          @Override
          protected Object[][] getContents() {
            return new Object[][] {
                {RulesTextLoader.UI_BUNDLE_LOCALE_TAG_KEY, "  es  "},
            };
          }
        };
    RulesTextLoader loader = new RulesTextLoader(rulesDir);
    assertEquals("S", loader.load("g", RulesTextLoader.localeFromUiBundle(b)));
  }

  @Test
  void localeFromUiBundle_emptyTagDefaultsToEn(@TempDir Path dir) throws Exception {
    Path rulesDir = dir.resolve("rules");
    Files.createDirectories(rulesDir);
    Files.writeString(rulesDir.resolve("g_en.txt"), "E", StandardCharsets.UTF_8);
    ResourceBundle b =
        new ListResourceBundle() {
          @Override
          protected Object[][] getContents() {
            return new Object[][] {
                {RulesTextLoader.UI_BUNDLE_LOCALE_TAG_KEY, "   "},
            };
          }
        };
    assertEquals("E", new RulesTextLoader(rulesDir).load("g", RulesTextLoader.localeFromUiBundle(b)));
  }

  @Test
  void localeFromUiBundle_enUsTagUsesEnLanguage(@TempDir Path dir) throws Exception {
    Path rulesDir = dir.resolve("rules");
    Files.createDirectories(rulesDir);
    Files.writeString(rulesDir.resolve("g_en.txt"), "US", StandardCharsets.UTF_8);
    ResourceBundle b =
        new ListResourceBundle() {
          @Override
          protected Object[][] getContents() {
            return new Object[][] {
                {RulesTextLoader.UI_BUNDLE_LOCALE_TAG_KEY, "en-US"},
            };
          }
        };
    assertEquals("US", new RulesTextLoader(rulesDir).load("g", RulesTextLoader.localeFromUiBundle(b)));
  }

  @Test
  void load_prefersPrimaryLocaleOverEnglishFallback(@TempDir Path dir) throws Exception {
    Path rulesDir = dir.resolve("rules");
    Files.createDirectories(rulesDir);
    Files.writeString(rulesDir.resolve("x_es.txt"), "primaria", StandardCharsets.UTF_8);
    Files.writeString(rulesDir.resolve("x_en.txt"), "secondary", StandardCharsets.UTF_8);
    RulesTextLoader loader = new RulesTextLoader(rulesDir);
    assertEquals("primaria", loader.load("x", Locale.forLanguageTag("es")));
  }

  @Test
  void load_englishMissingReturnsNullEvenIfOtherLanguageExists(@TempDir Path dir) throws Exception {
    Path rulesDir = dir.resolve("rules");
    Files.createDirectories(rulesDir);
    Files.writeString(rulesDir.resolve("y_fr.txt"), "FR", StandardCharsets.UTF_8);
    RulesTextLoader loader = new RulesTextLoader(rulesDir);
    assertNull(loader.load("y", Locale.ENGLISH));
  }

  @Test
  void uiBundleLocaleTagKey_matchesPropertyKeyUsedByBundles() {
    assertEquals("app.localeTag", RulesTextLoader.UI_BUNDLE_LOCALE_TAG_KEY);
  }
}
