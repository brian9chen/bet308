package oogasalad.model.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.authoring.Phase;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.Procedure;
import oogasalad.model.authoring.Step;
import oogasalad.model.authoring.ZoneDefinition;
import org.junit.jupiter.api.Test;

class GameValidatorTest {

  private final GameValidator validator = new GameValidator();

  @Test
  void validate_EmptyPhaseOrder_ProducesEmptyPhaseOrderError() {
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
  void validate_MinPlayersZero_ProducesMinPlayersError() {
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
  void validate_MaxBelowMin_ProducesPlayerRangeError() {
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
  void validate_OrphanPhaseNotInOrder_WarningNoErrors() {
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

  @Test
  void validate_DepositInUnreachableProcedure_DoesNotSurfacePoolOrReachability() {
    Step.Action badPool =
        new Step.Action("depositToPool", Map.of("pool", "neverDefined"));
    Procedure unreachable = new Procedure(List.of(), List.of(badPool));
    Procedure reachable = new Procedure(List.of(), List.of());

    Phase main =
        new Phase(List.of(new Step.Call("reachable", Map.of())));
    ZoneDefinition zone =
        new ZoneDefinition("draw", null, Map.of(), "stack", false);

    GameDefinition def =
        new GameDefinition(
            Map.of(),
            Map.of(),
            Map.of("draw", zone),
            Map.of(),
            new PlayerDefinition("D", "Dealer", "human", 0),
            Map.of(),
            List.of("main"),
            Map.of("main", main),
            Map.of(),
            null,
            null,
            Map.of("reachable", reachable, "unreachable", unreachable),
            new GameMeta("T", "", 1, 4, "g", null),
            Map.of());

    List<String> issues = validator.validate(def);
    assertFalse(issues.stream().anyMatch(i -> i.contains("unreachable")));
    assertFalse(issues.stream().anyMatch(i -> i.contains("neverDefined")));
    assertFalse(
        issues.stream().anyMatch(i -> i.contains("uses pool actions") && i.contains("pools")));
  }

  @Test
  void validate_ReachableProcUnknownPool_ProducesPoolNameWarnings() {
    Step.Action badPool =
        new Step.Action("depositToPool", Map.of("pool", "missingPool"));
    Procedure reachableProc = new Procedure(List.of(), List.of(badPool));

    Phase main =
        new Phase(List.of(new Step.Call("reachableProc", Map.of())));
    ZoneDefinition zone =
        new ZoneDefinition("draw", null, Map.of(), "stack", false);

    GameDefinition def =
        new GameDefinition(
            Map.of(),
            Map.of(),
            Map.of("draw", zone),
            Map.of(),
            new PlayerDefinition("D", "Dealer", "human", 0),
            Map.of(),
            List.of("main"),
            Map.of("main", main),
            Map.of(),
            null,
            null,
            Map.of("reachableProc", reachableProc),
            new GameMeta("T", "", 1, 4, "g", null),
            Map.of());

    List<String> issues = validator.validate(def);
    assertTrue(issues.stream().anyMatch(i -> i.contains("missingPool")));
    assertTrue(
        issues.stream().anyMatch(i -> i.contains("uses pool actions") && i.contains("pools")));
  }
}
