package oogasalad.model.authoring.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import oogasalad.model.authoring.GameDefinition;
import org.junit.jupiter.api.Test;

class AuthoringResultTest {

  @Test
  void record_accessors() {
    GameDefinition def = new GameDefinition(
        java.util.Map.of(),
        java.util.Map.of(),
        java.util.Map.of(),
        java.util.Map.of(),
        null,
        java.util.Map.of(),
        java.util.List.of(),
        java.util.Map.of());
    Path path = Path.of("/tmp/out.json");
    List<String> issues = List.of("[WARN] ok");
    AuthoringResult r = new AuthoringResult(def, path, issues);
    assertSame(def, r.definition());
    assertEquals(path, r.savedPath());
    assertEquals(issues, r.validationIssues());
  }

  @Test
  void emptyIssuesList() {
    AuthoringResult r =
        new AuthoringResult(
            new GameDefinition(
                java.util.Map.of(),
                java.util.Map.of(),
                java.util.Map.of(),
                java.util.Map.of(),
                null,
                java.util.Map.of(),
                java.util.List.of(),
                java.util.Map.of()),
            Path.of("x"),
            List.of());
    assertTrue(r.validationIssues().isEmpty());
  }
}
