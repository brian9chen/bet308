package oogasalad.view.authoring.step;

import java.util.List;

/**
 * Immutable snapshot of available game-object names, used by {@link StepEditorPanel} to populate
 * dropdown selectors for zones, decks, pools, players, phases, procedures, and game parameters
 * (names referenced as {@code $params.name} in expressions).
 *
 * @author Michael Lei
 */
public record StepEditorContext(
    List<String> zoneIds,
    List<String> perPlayerZoneIds,
    List<String> deckIds,
    List<String> poolIds,
    List<String> playerIds,
    List<String> phaseNames,
    List<String> procedureNames,
    List<String> paramNames
) {

  public static StepEditorContext empty() {
    return new StepEditorContext(
        List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
  }
}
