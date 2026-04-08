package oogasalad.model.config.authoring;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Compatibility matrix checks for custom authoring selections.
 *
 * @author Allen Yao
 */
public final class CustomGameDefinitionValidator {

  private static final Set<GameCapability> WIN_CONDITIONS = Set.of(
      GameCapability.WIN_HAND_TOTAL,
      GameCapability.WIN_HAND_RANKING,
      GameCapability.WIN_EMPTY_HAND);

  private CustomGameDefinitionValidator() {}

  public static List<String> validate(CustomGameDefinition definition) {
    List<String> issues = new ArrayList<>();
    Set<GameCapability> caps = definition.capabilities();

    if (caps.isEmpty()) {
      issues.add("At least one capability must be selected");
    }

    long winConditionCount = caps.stream().filter(WIN_CONDITIONS::contains).count();
    if (winConditionCount != 1) {
      issues.add("Exactly one win condition capability must be selected");
    }

    if (caps.contains(GameCapability.FOLDABLE) && !caps.contains(GameCapability.BETTABLE)) {
      issues.add("FOLDABLE requires BETTABLE");
    }

    if (caps.contains(GameCapability.CALL_UNO) && !caps.contains(GameCapability.DRAW_PLAY)) {
      issues.add("CALL_UNO requires DRAW_PLAY");
    }

    if (caps.contains(GameCapability.BETTABLE)
        && !caps.contains(GameCapability.WIN_HAND_TOTAL)
        && !caps.contains(GameCapability.WIN_HAND_RANKING)) {
      issues.add("BETTABLE requires a hand-comparison style win condition");
    }

    if (caps.contains(GameCapability.HIT_STAND) && caps.contains(GameCapability.DRAW_PLAY)) {
      issues.add("HIT_STAND and DRAW_PLAY are mutually exclusive turn-action models");
    }

    return List.copyOf(issues);
  }

  public static void assertValid(CustomGameDefinition definition) {
    List<String> issues = validate(definition);
    if (!issues.isEmpty()) {
      throw new IllegalArgumentException(String.join("; ", issues));
    }
  }
}
