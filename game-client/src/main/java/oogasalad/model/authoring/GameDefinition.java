package oogasalad.model.authoring;

import java.util.List;
import java.util.Map;

/**
 * Complete game definition loaded from JSON. This is the source of truth for an authored game — it
 * contains all static definitions needed to instantiate and run a game session.
 *
 * <h2>Minimal JSON shape (Phase 0 baseline)</h2>
 *
 * <p>Required for a runnable game:
 *
 * <ul>
 *   <li>{@code meta} — display name, description, player count, category, icon (see {@link
 *       GameMeta})
 *   <li>{@code deckSource} — path to a card list JSON (resolved relative to the game file), used
 *       with {@code rankValues} to synthesize {@link CardTemplate}s when {@code cardTypes} is
 *       omitted
 *   <li>{@code rankValues} — map of rank string to list of numeric values (e.g. blackjack)
 *   <li>{@code decks} — {@link DeckDefinition} map (deck id → shuffle/draw/reshuffle and optional
 *       explicit card lists)
 *   <li>{@code zones} — {@link ZoneDefinition} map
 *   <li>{@code players} — static {@link PlayerDefinition}s (e.g. dealer + placeholders); {@code
 *       playerTemplate} describes dynamically added humans
 *   <li>{@code params} — {@link GameParameter} map (typed defaults for rules)
 *   <li>{@code phaseOrder} — ordered list of phase keys
 *   <li>{@code phases} — map of phase name → {@link Phase} (each has {@code steps}: JSON array of
 *       {@link Step} objects with a {@code type} discriminator: {@code action}, {@code if}, {@code
 *       forEach}, {@code while}, {@code call})
 * </ul>
 *
 * <p>Optional sections merged or used when present: {@code cardTypes}, {@code cardEffects}, {@code
 * turnStructure}, {@code aiStrategy}, {@code procedures}, {@code pools}, {@code authoringZoneLayout}
 * (authoring-only normalized x/y per zone id for the table canvas). Built-in procedures are
 * loaded from classpath ({@code /procedures/builtins.json}) and merged with file-defined {@code
 * procedures}.
 *
 * @author Michael Lei
 */
public record GameDefinition(
    Map<String, CardTemplate> cardTypes,
    Map<String, DeckDefinition> decks,
    Map<String, ZoneDefinition> zones,
    Map<String, PlayerDefinition> players,
    PlayerDefinition playerTemplate,
    Map<String, GameParameter> params,
    List<String> phaseOrder,
    Map<String, Phase> phases,
    Map<String, CardEffect> cardEffects,
    TurnStructure turnStructure,
    AiStrategy aiStrategy,
    Map<String, Procedure> procedures,
    GameMeta meta,
    Map<String, PoolDefinition> pools,
    String deckSource,
    Map<String, List<Integer>> rankValues,
    Map<String, List<Double>> authoringZoneLayout
) {

  /** Backwards-compatible constructor for existing code that uses only the base 8 fields. */
  public GameDefinition(
      Map<String, CardTemplate> cardTypes,
      Map<String, DeckDefinition> decks,
      Map<String, ZoneDefinition> zones,
      Map<String, PlayerDefinition> players,
      PlayerDefinition playerTemplate,
      Map<String, GameParameter> params,
      List<String> phaseOrder,
      Map<String, Phase> phases) {
    this(cardTypes, decks, zones, players, playerTemplate, params, phaseOrder, phases,
        Map.of(), null, null, Map.of(), null, Map.of(), null, Map.of(), Map.of());
  }

  /** Constructor without deckSource/rankValues for code that doesn't need them. */
  public GameDefinition(
      Map<String, CardTemplate> cardTypes,
      Map<String, DeckDefinition> decks,
      Map<String, ZoneDefinition> zones,
      Map<String, PlayerDefinition> players,
      PlayerDefinition playerTemplate,
      Map<String, GameParameter> params,
      List<String> phaseOrder,
      Map<String, Phase> phases,
      Map<String, CardEffect> cardEffects,
      TurnStructure turnStructure,
      AiStrategy aiStrategy,
      Map<String, Procedure> procedures,
      GameMeta meta,
      Map<String, PoolDefinition> pools) {
    this(cardTypes, decks, zones, players, playerTemplate, params, phaseOrder, phases,
        cardEffects, turnStructure, aiStrategy, procedures, meta, pools, null, Map.of(), Map.of());
  }
}
