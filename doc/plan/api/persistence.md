# Persistence & Navigation

## Overview
This API handles save/load/undo so the game doesn’t lose state:
- save game
- load game
- undo last action

On-disk saves use **JSON**: **`SerializedState`** wraps JSON text plus a **schema version** so older files can be rejected or migrated predictably. (Same project-wide convention as authoring output—see `doc/SCOPE_PLANNING.md`.)

We use exceptions for bad files instead of crashing. The JavaFX file chooser stays in the View.

## Classes
```java
package oogasalad.api.persistence;

import oogasalad.api.engine.GameSession;
import oogasalad.api.model.GameState;

/**
 * Serialized representation of a saved session.
 *
 * Keeping it as a string allows the persistence layer to remain independent from file I/O
 * and lets UI call into file chooser dialogs.
 */
interface SerializedState {
    String json();
    int schemaVersion();
}

/**
 * Captures an in-memory snapshot for undo.
 */
interface GameStateSnapshot {
    GameState restoredState();
}

/**
 * Serializer used for save/load and snapshot persistence.
 */
interface StateSerializer {
    /**
     * Serialize the authoritative game state into a safe portable representation.
     *
     * @throws SerializationException if the state cannot be serialized (unsupported structures).
     */
    SerializedState serialize(GameState state) throws SerializationException;

    /**
     * Restore a game state from a previously serialized representation.
     *
     * Implementations must validate schema version and required fields.
     *
     * @throws SerializationException if restoration fails or schema is incompatible.
     */
    GameState restore(SerializedState serialized) throws SerializationException;
}

/**
 * Undo manager for one round.
 *
 * This API is intentionally round-scoped because we usually want undo limited to a round.
 */
interface UndoStack {
    void push(GameStateSnapshot snapshot);
    GameStateSnapshot pop() throws NoUndoAvailableException;
    boolean canUndo();
}

/**
 * Service used to apply restoration to the running engine.
 * The engine remains the authority for phase sequencing after restoration.
 */
interface GameStateRestorationService {
    void restoreToSession(GameSession session, GameState restoredState);
}

/**
 * Provides the “rules reference” document content for a given game.
 * The UI renders it (e.g., WebView in JavaFX) but persistence loads it from resources.
 */
interface RulesDocumentProvider {
    /**
     * @return markdown content for the provided game id (e.g., blackjack rules.md).
     */
    String loadRulesMarkdown(String gameId) throws ResourceNotFoundException;
}

/**
 * Thrown when serialized payload is invalid/incompatible.
 */
class SerializationException extends Exception {
    public SerializationException(String message) { super(message); }
    public SerializationException(String message, Throwable cause) { super(message, cause); }
}

class NoUndoAvailableException extends Exception {
    public NoUndoAvailableException(String message) { super(message); }
}

class ResourceNotFoundException extends Exception {
    public ResourceNotFoundException(String message) { super(message); }
}
```

## Details
Examples:
- serialize current `GameState` to JSON text.
- parse JSON back to `GameState` and call `session.replaceState(...)`.
- keep a stack of snapshots for undo.

## Considerations
We should decide what counts as “one action” for undo (ex: does Split undo both the split + the extra deal?).

