# Authoring Environment

## Overview
This API is for the authoring tool. The goal is to let someone build a playable game by choosing an archetype (Blackjack/Poker/UNO) and then customizing:
- rules config (house rules)
- deck/cards (including non-standard decks)

We want the authoring GUI in `view` to talk only to interfaces in `authoring`. If the author creates something invalid, we return a clear error.

**Interchange:** **`GameSpec`** and related definitions are **saved to and loaded from `.json` files** (or equivalent JSON text). That is the single canonical format shared with the player runtime—see `doc/SCOPE_PLANNING.md` (“Data files (JSON)”).

## Classes
```java
package oogasalad.api.authoring;

import java.util.List;
import java.util.Map;

/**
 * A lightweight “game description” produced by the authoring environment.
 * It is intentionally data-like so it maps cleanly to JSON on disk.
 */
public interface GameSpec {
    String gameId();
    String displayName();
    String archetypeId(); // ex: "BLACKJACK", "POKER", "UNO"
    Map<String, Object> rulesConfig(); // house rules and knobs
    List<CardDef> cards();             // supports custom decks
    List<ZoneDef> zones();             // supports custom zone layouts
}

/** Card definition that works for standard cards and custom decks. */
public interface CardDef {
    String cardId();                   // stable identity key for saving + rendering
    Map<String, Object> attributes();  // ex: rank/suit OR UNO color/type, etc.
}

/** Zone definition used by rules + UI to agree on “where things go”. */
public interface ZoneDef {
    String name();                     // ex: "DRAW", "DISCARD", "P1_HAND"
    String type();                     // ex: "PILE", "HAND", "GRID"
}

/** Converts a GameSpec into something the engine can load/run. */
public interface GameSpecCompiler {
    CompiledGame compile(GameSpec spec) throws InvalidGameSpecException;
}

/** Engine-loadable version of the authoring output. */
public interface CompiledGame {
    String gameId();
    String archetypeId();
}

/** Thrown when a spec is missing fields or has illegal values. */
public class InvalidGameSpecException extends Exception {
    public InvalidGameSpecException(String message) { super(message); }
}
```

## Details
- Custom poker variants: Poker rules should read `rulesConfig()` for things like number of betting rounds, how many community cards per stage, and hand-ranking rules.
- Custom decks: `CardDef` doesn’t assume rank/suit. The UI can render cards using `cardId + attributes`.
- Validation: the compiler is the “final check” before play; it prevents broken games from crashing the engine.

## Considerations
- We need to decide a small set of required config keys per archetype (Poker/Blackjack/UNO), otherwise authoring will be too unstructured.
- `Map<String,Object>` is flexible, but we will need good validation messages so authors know what to fix.

