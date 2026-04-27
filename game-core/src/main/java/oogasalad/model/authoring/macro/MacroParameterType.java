package oogasalad.model.authoring.macro;

/**
 * Declares how a macro parameter is collected in the UI and which {@link MacroAuthoringContext}
 * list backs the default choices.
 *
 * @author Andrew Li
 */
public enum MacroParameterType {

  /** Deck id from the Decks tab ({@link MacroAuthoringContext#deckIds()}). */
  DECK_ID,
  /** Any zone id ({@link MacroAuthoringContext#zoneIds()}). */
  ZONE_ID,
  /** Per-player zones only ({@link MacroAuthoringContext#perPlayerZoneIds()}). */
  PER_PLAYER_ZONE_ID,
  /** Pool id ({@link MacroAuthoringContext#poolIds()}). */
  POOL_ID,
  /** Player id ({@link MacroAuthoringContext#playerIds()}). */
  PLAYER_ID,
  /** Phase name ({@link MacroAuthoringContext#phaseNames()}). */
  PHASE_NAME,
  /** Procedure name ({@link MacroAuthoringContext#procedureNames()}). */
  PROCEDURE_NAME,
  /** Free-form string. */
  STRING,
  /** Whole number (parsed as {@link Integer}). */
  INTEGER,
  /**
   * Fixed set of string values from {@link MacroParameterSpec#options()} in {@code index.json}
   * (non-editable combo in the dialog).
   */
  CHOICE;

  /**
   * Parses the {@code type} field from {@code macros/.../index.json} (e.g. {@code "deckId"}).
   */
  public static MacroParameterType fromWire(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new IllegalArgumentException("Macro parameter type is blank");
    }
    return switch (raw.trim()) {
      case "deckId" -> DECK_ID;
      case "zoneId" -> ZONE_ID;
      case "perPlayerZoneId" -> PER_PLAYER_ZONE_ID;
      case "poolId" -> POOL_ID;
      case "playerId" -> PLAYER_ID;
      case "phaseName" -> PHASE_NAME;
      case "procedureName" -> PROCEDURE_NAME;
      case "string" -> STRING;
      case "integer" -> INTEGER;
      case "choice" -> CHOICE;
      default ->
          throw new IllegalArgumentException("Unknown macro parameter type: " + raw);
    };
  }
}
