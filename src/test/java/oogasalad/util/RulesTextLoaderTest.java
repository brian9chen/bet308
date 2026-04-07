package oogasalad.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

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
}
