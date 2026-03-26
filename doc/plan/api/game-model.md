# Game Model

## Overview
This API is the shared data model for all games. The engine, rules, UI, and persistence all talk through these types.

Key idea: cards are not forced to be “rank/suit”. A card is `cardId + attributes`, so UNO/poker/blackjack/custom decks can all use the same model (your stated goal).

## Classes
```java
package oogasalad.api.model;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * High-level phase of the game session.
 *
 * The engine drives phase transitions; rules are invoked based on the current phase.
 */
enum GamePhase {
    BETTING,
    PLAYER_TURN,
    DEALER_TURN,
    ROUND_RESOLVED
}

/**
 * Normalized action request accepted from UI/bots.
 *
 * Validation and execution are owned by the rules API; the engine gates turn ownership.
 */
interface GameAction {
    String playerId();
    ActionType type();
    ActionPayload payload();
}

/**
 * Actions required to satisfy the blackjack UX and generalized for other genre variations.
 */
enum ActionType {
    PLACE_BET,
    HIT,
    STAND,
    DOUBLE_DOWN,
    SPLIT,
    SURRENDER,
    COMMIT_INSURANCE,
    DEAL,
    NEW_ROUND,
    UNDO
}

/**
 * Generic payload for actions.
 *
 * The engine/rules treat payload fields as optional; validity depends on action type and current state.
 */
interface ActionPayload {
    Optional<Integer> betAmount();
    Optional<Integer> sideBetAmount();
    Optional<String> targetHandId();
    Map<String, Object> rawAttributes();
}

/**
 * The authoritative mutable game state.
 *
 * Implementations must support:
 * - multiple hands per player (split games)
 * - card face-up flags (e.g., dealer hole card until reveal)
 * - zone/card storage for draw/discard rendering
 * - bet and outcome tracking for history/statistics/persistence
 */
interface GameState {
    GamePhase phase();
    int roundNumber();

    List<PlayerState> players();
    Optional<PlayerState> findPlayer(String playerId);

    /** The active player identity for turn gating. */
    Optional<String> activePlayerId();

    /**
     * The active hand identity for action execution during `PLAYER_TURN`.
     * For split hands, sequencing is defined by this pointer.
     */
    Optional<String> activeHandId();

    /**
     * Zone access for card storage and UI rendering.
     *
     * Zone names are stable labels known by the game rules implementation.
     */
    List<ZoneState> zones();
    Optional<ZoneState> findZone(String zoneName);

    /**
     * Returns the well-known zone name for a player's hand at a specific hand index.
     * This supports consistent use by the `Rules` card operation helpers.
     */
    String handZoneName(String playerId, int handIndex);

    /** Returns the well-known zone name for the dealer's hand at index 0 (if applicable). */
    String dealerHandZoneName();

    /** Convenience for tracking and rendering outcomes in end-of-round summary UI. */
    List<RoundHistoryEntry> roundHistory();
}

/**
 * Represents a player (human or dealer/bot).
 */
interface PlayerState {
    String playerId();
    String displayName();

    /** Balance for betting payouts and chip accounting. */
    int balance();

    /** Generic extensibility for game-specific attributes (ex: balance, wins, etc.). */
    Map<String, Object> attributes();

    /** Hands for this player (split generates additional hands). */
    List<HandState> hands();

    Optional<HandState> findHand(String handId);

    /** Pending side bet used by insurance-like mechanics (if enabled by the ruleset). */
    Optional<Integer> pendingInsuranceSideBet();
}

/**
 * Represents a single hand played by a player.
 */
interface HandState {
    String handId();

    /** Cards in the hand; order is the deal order used for animations. */
    List<CardInstance> cards();

    /** Current bet amount tied to this hand (split charges an additional bet). */
    int betAmount();

    HandStatus status();

    /** Pre-computed value can be stored for UI; otherwise rules can compute on demand. */
    int handValue();

    Optional<Integer> finalNetDelta(); // set during resolveRound for history/statistics.
}

enum HandStatus {
    ACTIVE,
    STANDING,
    BUST,
    SURRENDERED,
    BLACKJACK
}

/**
 * Represents a physically distinct card instance in a zone/hand.
 *
 * The UI uses `faceUp` to decide whether it shows identity or a generic back.
 * The UI rendering layer uses `cardId` + attributes to look up image assets.
 */
interface CardInstance {
    String instanceId();

    /** Opaque deck identity key. */
    String cardId();

    /** True when UI may reveal card identity (ex: dealer hole card reveal). */
    boolean faceUp();

    /** Arbitrary attributes for custom decks. */
    Map<String, Object> attributes();
}

/**
 * Card container used by the engine/rules to model draw/discard and hands.
 */
interface ZoneState {
    String zoneName();
    ZoneType type();
    List<CardInstance> cards();
}

enum ZoneType {
    DRAW_PILE,
    DISCARD_PILE,
    HAND,
    GRID
}

/**
 * A single per-player outcome record used by:
 * Used by history panels and statistics.
 */
interface RoundHistoryEntry {
    int roundNumber();
    String playerId();

    /** Outcome category for summary UI. */
    OutcomeType outcome();

    /** Bet placed for the player in that round (for blackjack, typically tied to main hand). */
    int betAmount();

    /** Net chip change applied to balance (positive win, negative loss). */
    int netChipDelta();
}

enum OutcomeType {
    WIN,
    LOSS,
    PUSH,
    BLACKJACK,
    BUST
}
```

## Details
Examples:
- Split hands: a player can have multiple `HandState`s.
- Face-down cards: `CardInstance.faceUp()` supports hidden cards.
- History: `roundHistory()` supports history panels and session recap.

## Considerations
We’ll need consistent zone naming conventions (constants) so rules/UI agree.

