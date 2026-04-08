package oogasalad.model.rules.composable.outcomes;

import oogasalad.model.rules.composable.OutcomeModel;

/**
 * Outcome model for winner-takes-all style rounds.
 *
 * @param winnerId resolved winner id
 */
public record WinnerOnlyOutcome(String winnerId) implements OutcomeModel {}

