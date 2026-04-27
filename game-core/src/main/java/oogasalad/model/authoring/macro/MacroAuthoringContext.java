package oogasalad.model.authoring.macro;

import java.util.List;

/**
 * Read-only snapshot of authoring state from other tabs, used to populate macro parameter dialogs.
 * Built by the authoring shell (e.g. {@code AuthoringView}) whenever a parameterized macro runs.
 *
 * @author Andrew Li
 */
public record MacroAuthoringContext(
    List<String> deckIds,
    List<String> zoneIds,
    List<String> perPlayerZoneIds,
    List<String> poolIds,
    List<String> playerIds,
    List<String> phaseNames,
    List<String> procedureNames) {

  public MacroAuthoringContext {
    deckIds = List.copyOf(deckIds);
    zoneIds = List.copyOf(zoneIds);
    perPlayerZoneIds = List.copyOf(perPlayerZoneIds);
    poolIds = List.copyOf(poolIds);
    playerIds = List.copyOf(playerIds);
    phaseNames = List.copyOf(phaseNames);
    procedureNames = List.copyOf(procedureNames);
  }

  public static MacroAuthoringContext empty() {
    return new MacroAuthoringContext(
        List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
  }

  /** Returns the id list that backs the given parameter type in the dialog. */
  public List<String> idsFor(MacroParameterType type) {
    return switch (type) {
      case DECK_ID -> deckIds;
      case ZONE_ID -> zoneIds;
      case PER_PLAYER_ZONE_ID -> perPlayerZoneIds;
      case POOL_ID -> poolIds;
      case PLAYER_ID -> playerIds;
      case PHASE_NAME -> phaseNames;
      case PROCEDURE_NAME -> procedureNames;
      case STRING, INTEGER, CHOICE -> List.of();
    };
  }
}
