package oogasalad.model.config;

import oogasalad.model.rules.GameRules;

/**
 * Bundle containing assembled game rules and the component descriptor used to build them.
 *
 * @param rules assembled rule engine
 * @param descriptor resolved component descriptor
 */
public record AssembledGameRules(GameRules rules, GameAssemblyDescriptor descriptor) {}

