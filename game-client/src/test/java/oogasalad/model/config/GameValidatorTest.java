package oogasalad.model.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.authoring.Phase;
import oogasalad.model.authoring.PlayerDefinition;
import org.junit.jupiter.api.Test;

class GameValidatorTest {

  private final GameValidator validator = new GameValidator();

  @Test
  void emptyPhaseOrderIsError() {
    GameDefinition def =
        new GameDefinition(
            Map.of(),
            Map.of(),
            Map.of(),
            Map.of(),
            new PlayerDefinition(null, "P", "human", 0),
            Map.of(),
            List.of(),
            Map.of());
    List<String> issues = validator.validate(def);
    assertTrue(issues.stream().anyMatch(i -> i.contains("phaseOrder is empty")));
    assertTrue(GameValidator.hasErrors(issues));
  }

  @Test
  void minPlayersBelowOneIsError() {
    GameDefinition def =
        new GameDefinition(
            Map.of(),
            Map.of(),
            Map.of(),
            Map.of(),
            new PlayerDefinition(null, "P", "human", 0),
            Map.of(),
            List.of("main"),
            Map.of("main", new Phase(List.of())),
            Map.of(),
            null,
            null,
            Map.of(),
            new GameMeta("X", "", 0, 4, "g", null),
            Map.of());
    List<String> issues = validator.validate(def);
    assertTrue(issues.stream().anyMatch(i -> i.contains("minPlayers")));
    assertTrue(GameValidator.hasErrors(issues));
  }

  @Test
  void maxPlayersLessThanMinPlayersIsError() {
    GameDefinition def =
        new GameDefinition(
            Map.of(),
            Map.of(),
            Map.of(),
            Map.of(),
            new PlayerDefinition(null, "P", "human", 0),
            Map.of(),
            List.of("main"),
            Map.of("main", new Phase(List.of())),
            Map.of(),
            null,
            null,
            Map.of(),
            new GameMeta("X", "", 3, 2, "g", null),
            Map.of());
    List<String> issues = validator.validate(def);
    assertTrue(issues.stream().anyMatch(i -> i.contains("maxPlayers")));
    assertTrue(GameValidator.hasErrors(issues));
  }

  @Test
  void phaseDefinedButNotInOrderIsWarningNotError() {
    GameDefinition def =
        new GameDefinition(
            Map.of(),
            Map.of(),
            Map.of(),
            Map.of(),
            new PlayerDefinition(null, "P", "human", 0),
            Map.of(),
            List.of("main"),
            Map.of(
                "main", new Phase(List.of()),
                "orphan", new Phase(List.of())),
            Map.of(),
            null,
            null,
            Map.of(),
            new GameMeta("T", "", 1, 4, "g", null),
            Map.of());
    List<String> issues = validator.validate(def);
    assertTrue(issues.stream().anyMatch(i -> i.contains("orphan") && i.contains("phaseOrder")));
    assertFalse(GameValidator.hasErrors(issues));
  }
}
