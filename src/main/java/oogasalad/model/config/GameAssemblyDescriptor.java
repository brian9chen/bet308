package oogasalad.model.config;

/**
 * Resolved component ids used to assemble one game's rules object.
 *
 * @param gameId game identifier
 * @param flowComponent flow component id
 * @param bettingComponent betting component id
 * @param winConditionComponent win condition component id
 * @param dealComponent deal component id
 * @param actionComponent action-flow component id
 * @param settlementComponent settlement component id
 */
public record GameAssemblyDescriptor(
    String gameId,
    String flowComponent,
    String bettingComponent,
    String winConditionComponent,
    String dealComponent,
    String actionComponent,
    String settlementComponent) {}

