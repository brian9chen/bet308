# Game Rules

## Overview
This API is where the game logic lives (Blackjack rules, Poker rules, UNO rules, etc.).

The engine calls rules to:
- validate actions
- apply actions (hit/stand/split, etc.)
- resolve dealer + payouts for that game

Rules are part of the Model side (no JavaFX) and should be configurable through a map of settings loaded from resources.

## Classes
```java
package oogasalad.api.rules;

import oogasalad.api.model.GameAction;
import oogasalad.api.model.GameState;
import java.util.Map;
import java.util.Optional;

/**
 * Game-specific logic that the engine can delegate to.
 *
 * Note on extensibility: A single engine supports multiple games; therefore this interface is
 * deliberately small and protocol-based. Concrete rules classes should be open to extension
 * via configuration (e.g., `RulesConfig` keys) rather than requiring engine changes.
 */
interface GameRules {
    String gameId();

    void setupDeck(RulesSetupContext ctx) throws RulesSetupException;

    ValidationResult validateAction(GameAction action, String playerId, GameState state) throws RulesValidationException;

    void applyAction(GameAction action, String playerId, GameState state) throws RulesExecutionException;

    void resolveRound(GameState state) throws RulesExecutionException;
}

/**
 * Result of validation for UI messaging.
 */
interface ValidationResult {
    boolean valid();
    Optional<String> message();
}

/**
 * Context provided to `setupDeck`.
 *
 * Provides a controlled way to mutate the state structure (zones) and populate the deck.
 */
interface RulesSetupContext {
    RulesConfig config();
    GameState state();
}

/**
 * Context provided to `applyAction`, dealer hooks, and resolution.
 */
interface RulesExecutionContext {
    RulesConfig config();
    EventBus eventBus();
    CardOperations cardOps();
    BalanceOperations balanceOps();
    RandomSource randomSource();
}

/**
 * Rules configuration payload.
 *
 * Keys come from `GameSpec.rulesConfig()` and can be patched at runtime.
 */
interface RulesConfig {
    Map<String, Object> parameters();
}

/**
 * Thrown when deck setup fails due to invalid config/spec.
 */
class RulesSetupException extends Exception {
    public RulesSetupException(String message) { super(message); }
    public RulesSetupException(String message, Throwable cause) { super(message, cause); }
}

/** Thrown when validation cannot be performed due to inconsistent state. */
class RulesValidationException extends Exception {
    public RulesValidationException(String message) { super(message); }
    public RulesValidationException(String message, Throwable cause) { super(message, cause); }
}

/** Thrown when applying an action would violate rules invariants. */
class RulesExecutionException extends Exception {
    public RulesExecutionException(String message) { super(message); }
    public RulesExecutionException(String message, Throwable cause) { super(message, cause); }
}
```

## Details
Examples:
- Engine calls `validateAction()` before `applyAction()`.
- Rules handle dealer behavior + payout logic inside `resolveRound()`.

## Considerations
We need to be careful that rules don’t assume “rank/suit” so custom decks still work.

