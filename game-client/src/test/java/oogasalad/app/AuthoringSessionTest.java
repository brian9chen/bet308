package oogasalad.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.util.ResourcePaths;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthoringSessionTest {

  @BeforeEach
  @AfterEach
  void resetResourcePathCache() {
    ResourcePaths.clearCacheForTests();
  }

  @Test
  void hasErrors_reflectsErrorPrefix() {
    AuthoringSession session = new AuthoringSession();
    assertFalse(session.hasErrors(List.of("[WARN] only")));
    assertTrue(session.hasErrors(List.of("[WARN] ok", "[ERROR] bad")));
  }

  @Test
  void currentFile_roundTripAndResolveLayoutHint() {
    AuthoringSession session = new AuthoringSession();
    assertNull(session.getCurrentFile());
    Path hintWhenUnset = session.resolveLayoutHint();
    assertTrue(hintWhenUnset.toString().endsWith("unsaved_game.json"));

    Path custom = Path.of("/tmp/custom_game.json");
    session.setCurrentFile(custom);
    assertEquals(custom, session.getCurrentFile());
    assertEquals(custom, session.resolveLayoutHint());

    session.clearCurrentFile();
    assertNull(session.getCurrentFile());
  }

  @Test
  void discoverGameFiles_returnsSortedJsonNamesWithoutThrowing() {
    AuthoringSession session = new AuthoringSession();
    List<String> names = session.discoverGameFiles();
    assertNotNull(names);
    for (int i = 1; i < names.size(); i++) {
      assertTrue(names.get(i - 1).compareTo(names.get(i)) <= 0, "names should be sorted");
    }
    for (String n : names) {
      assertTrue(n.endsWith(".json"), n);
    }
  }

  @Test
  void validate_minimalDefinition_returnsIssueList() {
    AuthoringSession session = new AuthoringSession();
    GameDefinition def = minimalGameDefinition();
    List<String> issues = session.validate(def);
    assertNotNull(issues);
  }

  @Test
  void synthesizeCardTypes_badDeckSource_returnsEmptyMap() {
    AuthoringSession session = new AuthoringSession();
    session.setCurrentFile(ResourcePaths.gamesRoot().resolve("dummy.json"));
    Map<String, CardTemplate> out =
        session.synthesizeCardTypes("no_such_deck_file_xyz.json", Map.of());
    assertTrue(out.isEmpty());
  }

  private static GameDefinition minimalGameDefinition() {
    PlayerDefinition template = new PlayerDefinition(null, "Player", "human", 100);
    return new GameDefinition(
        Map.of(), Map.of(), Map.of(), Map.of(), template, Map.of(), List.of(), Map.of());
  }
}
