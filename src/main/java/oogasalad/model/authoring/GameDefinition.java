package oogasalad.model.authoring;

import java.util.List;
import java.util.Map;

/**
 * Complete game definition loaded from JSON. This is the source of truth for an authored game — it
 * contains all static definitions needed to instantiate and run a game session.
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
    Map<String, List<Integer>> rankValues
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
        Map.of(), null, null, Map.of(), null, Map.of(), null, Map.of());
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
        cardEffects, turnStructure, aiStrategy, procedures, meta, pools, null, Map.of());
  }
}
