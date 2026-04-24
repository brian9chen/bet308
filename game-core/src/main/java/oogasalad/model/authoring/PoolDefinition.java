package oogasalad.model.authoring;

/**
 * Defines a named money pool (e.g. a pot in poker). Pools are first-class containers for
 * accumulating and distributing money, replacing error-prone manual variable arithmetic.
 *
 * <p>Authors declare pools in the game definition and use pool-specific actions
 * ({@code depositToPool}, {@code collectBetsToPool}, {@code awardPool}) to manipulate them.
 * Pool values are queryable in expressions via {@code pool('name')}.
 *
 * @param id unique pool identifier used in actions and expressions
 * @param initialValue starting value of the pool each round (typically 0)
 * @author Michael Lei
 */
public record PoolDefinition(
    String id,
    int initialValue
) {}
