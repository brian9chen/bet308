# Player Runtime

## Overview
This API is the layer between JavaFX inputs and the engine. It:
- keeps a draft bet during BETTING
- converts clicks/keys into a `GameAction`
- submits to the engine and returns errors cleanly

## Classes
```java
package oogasalad.api.player;

import oogasalad.api.model.GameAction;

import java.util.Optional;

/**
 * A gateway abstraction that lets the player runtime submit actions to the engine.
 *
 * The engine API owns authoritative state changes; this gateway only expresses the interaction contract.
 */
interface GameEngineGateway {
    ActionAcknowledgement submit(GameAction action);
}

/**
 * Local bet draft state that exists only during the betting phase.
 * The draft is committed to the engine by dispatching `ActionType.PLACE_BET`
 * and then the UI triggers `ActionType.DEAL`.
 */
interface BetDraft {
    int pendingAmount();
}

/**
 * Manages bet denomination increments and decrements locally.
 *
 * UI-level rules (shape, non-negative values) live here; *game truth* (min bet, <= balance)
 * lives in `GameRules.validateAction` on `ActionType.PLACE_BET`.
 */
interface BetDraftController {
    void setPendingAmount(int amount) throws PlayerInputException;
    void increase(int denomination) throws PlayerInputException;
    void decrease(int denomination) throws PlayerInputException;
    BetDraft snapshot();
}

/**
 * Represents a user intent without enforcing engine-specific action semantics.
 * Example: kind="HIT", amount=empty; kind="+100", amount=100; kind="DEAL".
 */
interface Intent {
    String kind();
    Optional<Integer> amount();
}

/**
 * Builds concrete engine actions from user intents.
 *
 * Different implementations can target:
 * - button clicks
 * - keyboard shortcuts
 * - accessibility controls
 */
/**
 * Coordinates:
 * - draft betting flow
 * - mapping inputs to `GameAction`
 * - submitting to the engine via a gateway
 *
 * UI implementations should remain thin and delegate logic here.
 */
interface PlayerSessionController {
    void initialize(String playerId, BetDraftController betDraft, GameEngineGateway engineGateway);
    ActionAcknowledgement handle(Intent intent) throws PlayerInputException;
}

/** The engine responds with a lightweight acknowledgement so the UI can decide immediate feedback. */
interface ActionAcknowledgement {
    boolean accepted();
    Optional<String> errorMessage();
}

/** Checked input error: user entered invalid data or intent is not mappable. */
class PlayerInputException extends Exception {
    public PlayerInputException(String message) { super(message); }
    public PlayerInputException(String message, Throwable cause) { super(message, cause); }
}
```

## Details
This supports:
- bet draft changes update the UI immediately (no engine call).
- when the player commits, we send an action and rules validate it.
- hotkeys and buttons call the same handler.

Collaboration with other APIs:
- Sends `GameAction`s to the engine.
- Rules decide if it’s valid and update the model.

## Considerations
We should standardize intent names (constants or an enum) so we don’t get string typos.

