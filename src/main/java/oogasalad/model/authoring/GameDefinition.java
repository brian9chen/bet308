package oogasalad.model.authoring;

import java.util.List;
import java.util.Map;

/**
 * Complete game definition loaded from JSON. This is the source of truth for an authored game — it
 * contains all static definitions needed to instantiate and run a game session.
 *
 * @param cardTypes card templates keyed by type id
 * @param decks deck definitions keyed by deck id
 * @param zones zone definitions keyed by zone id
 * @param players statically defined players keyed by player id (e.g. dealer)
 * @param playerTemplate default template for dynamically added human players
 * @param params game parameters keyed by name
 * @param phaseOrder ordered phase names defining the gameflow sequence
 * @param phases phase definitions keyed by phase name
 */
public record GameDefinition(
    Map<String, CardTemplate> cardTypes,
    Map<String, DeckDefinition> decks,
    Map<String, ZoneDefinition> zones,
    Map<String, PlayerDefinition> players,
    PlayerDefinition playerTemplate,
    Map<String, GameParameter> params,
    List<String> phaseOrder,
    Map<String, Phase> phases
) {}
