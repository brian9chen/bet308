package oogasalad.view.dialog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ListResourceBundle;
import java.util.ResourceBundle;
import oogasalad.util.RulesTextLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * @author Lydia Jung
 */
class GameRulesDialogTest {

  @Test
  void resolveDisplayedRulesBody_returnsFileContentWhenPresent(@TempDir Path dir) throws Exception {
    Path rules = dir.resolve("rules");
    Files.createDirectories(rules);
    Files.writeString(rules.resolve("poker_en.txt"), "Full rules text", StandardCharsets.UTF_8);
    ResourceBundle ui = bundle("en", "MISSING");
    RulesTextLoader loader = new RulesTextLoader(rules);
    assertEquals(
        "Full rules text",
        GameRulesDialog.resolveDisplayedRulesBody("poker", ui, loader));
  }

  @Test
  void resolveDisplayedRulesBody_usesHelpMissingWhenNoFile(@TempDir Path dir) throws Exception {
    Files.createDirectories(dir.resolve("rules"));
    ResourceBundle ui = bundle("en", "No file here");
    RulesTextLoader loader = new RulesTextLoader(dir.resolve("rules"));
    assertEquals(
        "No file here",
        GameRulesDialog.resolveDisplayedRulesBody("uno", ui, loader));
  }

  @Test
  void resolveDisplayedRulesBody_usesHelpMissingWhenFileBlank(@TempDir Path dir) throws Exception {
    Path rules = dir.resolve("rules");
    Files.createDirectories(rules);
    Files.writeString(rules.resolve("blackjack_en.txt"), "  \n\t  ", StandardCharsets.UTF_8);
    ResourceBundle ui = bundle("en", "Blank file");
    RulesTextLoader loader = new RulesTextLoader(rules);
    assertEquals(
        "Blank file",
        GameRulesDialog.resolveDisplayedRulesBody("blackjack", ui, loader));
  }

  @Test
  void resolveDisplayedRulesBody_spanishTagLoadsEsFile(@TempDir Path dir) throws Exception {
    Path rules = dir.resolve("rules");
    Files.createDirectories(rules);
    Files.writeString(rules.resolve("blackjack_es.txt"), "Reglas ES", StandardCharsets.UTF_8);
    ResourceBundle ui = bundle("es", "missing");
    RulesTextLoader loader = new RulesTextLoader(rules);
    assertEquals(
        "Reglas ES",
        GameRulesDialog.resolveDisplayedRulesBody("blackjack", ui, loader));
  }

  @Test
  void resolveDisplayedRulesBody_spanishFallsBackToEnglishFile(@TempDir Path dir) throws Exception {
    Path rules = dir.resolve("rules");
    Files.createDirectories(rules);
    Files.writeString(rules.resolve("blackjack_en.txt"), "Rules EN", StandardCharsets.UTF_8);
    ResourceBundle ui = bundle("es", "missing");
    RulesTextLoader loader = new RulesTextLoader(rules);
    assertEquals(
        "Rules EN",
        GameRulesDialog.resolveDisplayedRulesBody("blackjack", ui, loader));
  }

  @Test
  void resolveDisplayedRulesBody_matchesRealEnglishBundleKeys(@TempDir Path dir) throws Exception {
    Path rules = dir.resolve("rules");
    Files.createDirectories(rules);
    ResourceBundle ui = ResourceBundle.getBundle("i18n.English");
    RulesTextLoader loader = new RulesTextLoader(rules);
    String missing = ui.getString("help.missing");
    assertEquals(
        missing,
        GameRulesDialog.resolveDisplayedRulesBody("nonexistent_game_xyz", ui, loader));
  }

  @Test
  void resolveDisplayedRulesBody_readsBundledDataRulesWhenPresent() throws Exception {
    Path dataRules = Path.of("data", "rules", "blackjack_en.txt");
    assumeTrue(Files.isRegularFile(dataRules), "checkout includes data/rules/blackjack_en.txt");
    ResourceBundle ui = ResourceBundle.getBundle("i18n.English");
    RulesTextLoader loader = new RulesTextLoader();
    String body = GameRulesDialog.resolveDisplayedRulesBody("blackjack", ui, loader);
    String fromDisk = Files.readString(dataRules, StandardCharsets.UTF_8);
    assertEquals(fromDisk.trim(), body.trim());
  }

  private static ResourceBundle bundle(String localeTag, String helpMissing) {
    return new ListResourceBundle() {
      @Override
      protected Object[][] getContents() {
        return new Object[][] {
            {RulesTextLoader.UI_BUNDLE_LOCALE_TAG_KEY, localeTag},
            {"help.missing", helpMissing},
            {"help.close", "Close"},
            {"help.dialogTitle", "Rules"}
        };
      }
    };
  }
}
