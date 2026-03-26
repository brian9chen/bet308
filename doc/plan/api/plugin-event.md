# Plugin & Event

## Overview
This API is how we keep parts of the project loosely coupled.

It has two main ideas:
- EventBus: engine/rules publish events, UI/plugins subscribe
- GameRegistry: main menu can list games by id and switch games without hardcoding if/else

## Classes
```java
package oogasalad.api.plugin;

import oogasalad.api.engine.GameSession;
import oogasalad.api.rules.GameRules;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * A game-agnostic event representation.
 *
 * `key()` uses a string instead of an enum so rules can emit new event types
 * without requiring framework code changes.
 */
interface GameEvent {
    /** Event key used for subscription routing (e.g., "ROUND_ENDED", "UNO_CALLED"). */
    String key();

    /** Arbitrary payload for listeners; payload schema is defined per event key. */
    Map<String, Object> payload();
}

/** Handler for an event. */
interface EventListener {
    void onEvent(GameEvent event);
}

/** A subscription handle to support unsubscription during scene transitions. */
interface EventSubscription {
    void unsubscribe();
}

/**
 * The central publish/subscribe mechanism.
 *
 * This interface must support:
 * - core framework events (round ended, invalid action)
 * - game-specific custom events emitted by rules
 */
interface EventBus {
    /**
     * Publish an event to all listeners subscribed to `event.key()`.
     * Implementations should guarantee listeners are invoked in deterministic order if required for UI consistency.
     */
    void publish(GameEvent event);

    /**
     * Subscribe to events by key.
     *
     * @return subscription handle so caller can unsubscribe.
     */
    EventSubscription subscribe(String eventKey, EventListener listener);
}

/**
 * Plugin entry point.
 *
 * Plugins attach to the framework through `PluginContext` and then subscribe to events.
 * The engine should not know plugin internals; plugins self-register via the bus.
 */
interface GamePlugin {
    /** Called when the plugin is installed for a specific session. */
    void onAttach(PluginContext context);
}

/**
 * Context passed to plugins.
 *
 * Keeps plugins decoupled: they receive only the session/event capabilities they need.
 */
interface PluginContext {
    GameSession session();
    EventBus eventBus();
}

/**
 * Factory for constructing game rule instances.
 *
 * This avoids forcing the engine to use reflection and supports Open/Closed extension.
 */
interface GameRulesFactory {
    GameRules create();
}

/**
 * Registry of game types that can be discovered by the authoring UI and main menu.
 */
interface GameRegistry {
    /**
     * Register a game by id.
     *
     * A developer can register a new game by id.
     * This design supports that via an overload, but implementations can also prefer factories.
     */
    void register(String gameId, GameRulesFactory factory);

    /**
     * Optional convenience for registration using reflection-based factories.
     *
     * Pros: matches how you'd normally register by class/supplier.
     * Cons: relies on class instantiation conventions and may complicate config injection.
     */
    void register(String gameId, Supplier<? extends GameRules> rulesSupplier);

    /** Returns factories for known games (main menu list). */
    List<String> listGameIds();

    /** Get a rules factory by id. */
    Optional<GameRulesFactory> getFactory(String gameId);
}

class UnknownGameException extends Exception {
    public UnknownGameException(String message) { super(message); }
    public UnknownGameException(String message, Throwable cause) { super(message, cause); }
}
```

## Details
Examples:
- Rules can publish `"UNO_CALLED"` and the UI can listen for it.
- A stats plugin can listen for `"ROUND_ENDED"` and store results.

## Considerations
String event keys are flexible, but we need constants so we don’t typo event names.

