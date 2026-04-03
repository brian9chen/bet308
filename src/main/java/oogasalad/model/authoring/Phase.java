package oogasalad.model.authoring;

import java.util.List;

/**
 * A named gameflow phase containing an ordered list of steps to execute.
 *
 * @param steps ordered steps that define this phase's behavior
 */
public record Phase(List<Step> steps) {}
