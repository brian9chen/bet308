package oogasalad.model.config;

import oogasalad.model.rules.composable.ActionCapability;
import oogasalad.model.rules.composable.DealPolicy;

/**
 * Resolved flow runtime pieces: deal and action logic with game id.
 *
 * @param gameId resolved game id
 * @param dealPolicy deal component implementation
 * @param actionCapability action-flow component implementation
 */
public record FlowRuntimeDefinition(
    String gameId,
    DealPolicy dealPolicy,
    ActionCapability actionCapability) {}

