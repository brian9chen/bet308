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
    DeckDef deck();                    // customizable deck: prototypes, counts, schema, derivations
    List<ZoneDef> zones();             // supports custom zone layouts
}

/**
 * Describes a full deck: which {@link CardPrototype}s appear and how many of each.
 * The compiler expands entries into concrete playable cards (stable ids + full attribute maps).
 */
public interface DeckDef {
    /** Optional label for authoring/UI; not required for gameplay. */
    String displayName();

    List<CardEntry> entries();
}

/**
 * One row in the deck recipe: {@code count} indistinguishable copies of {@code prototype}
 * (copies share identity for drawing probabilities; instances get unique ids at compile/run time).
 */
public interface CardEntry {
    CardPrototype prototype();

    int count();
}

/**
 * One logical card design in the deck recipe—a “king of hearts” row is one prototype multiplied by {@link CardEntry#count()}.
 * Holds main attribute values under a {@link CardSchema} (shared property names + derived-attribute rules).
 */
public interface CardPrototype {
    CardSchema schema();

    /**
     * Values for the schema’s {@link CardSchema#mainAttributeNames()}, e.g. rank=K, suit=hearts.
     * Keys must match the schema’s main attribute names exactly.
     */
    Map<String, Object> mainAttributeValues();
}

/**
 * Defines a category of {@link CardPrototype}: the set of main attribute <em>names</em> is fixed,
 * while each prototype supplies its own main <em>values</em>. Derived attributes are computed
 * from main values via {@link #derivations()}.
 */
public interface CardSchema {
    /** Stable id for this category (e.g. "STANDARD_FRENCH", "UNO_TILE"). */
    String id();

    /**
     * Names of authoritative attributes for prototypes in this schema (order may matter for display).
     * Every {@link CardPrototype} under this schema must supply exactly these keys in
     * {@link CardPrototype#mainAttributeValues()}.
     */
    List<String> mainAttributeNames();

    /**
     * Rules that populate derived attributes from main attributes.
     *
     * Example (poker): main attribute {@code suit} derives {@code color}; the rule’s map
     * encodes (1) that {@code color} comes from {@code suit}, and (2) for each suit value,
     * which color value applies (e.g. hearts → red, spades → black).
     */
    List<AttributeDerivation> derivations();
}

/**
 * One derivation: look up this prototype’s main value for {@code sourceMainAttribute}
 * and assign {@code derivedAttribute} using {@code mainValueToDerivedValue}.
 */
public interface AttributeDerivation {
    /** Must be one of {@link CardSchema#mainAttributeNames()}. */
    String sourceMainAttribute();

    /** Attribute name introduced on the materialized card (not listed as main on the schema). */
    String derivedAttribute();

    /**
     * For each allowed value of {@code sourceMainAttribute}, the value for {@code derivedAttribute}.
     * Example: "hearts" → "red", "diamonds" → "red", "clubs" → "black", "spades" → "black".
     */
    Map<String, Object> mainValueToDerivedValue();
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
- **Custom decks:** `DeckDef` describes the deck declaratively. Each `CardPrototype` ties **main** attributes to a `CardSchema`; **derived** attributes (e.g. `color` from `suit`) are filled only from `AttributeDerivation` maps, so authors don’t duplicate derived data on every prototype. The `GameSpecCompiler` **materializes** runtime-facing cards: stable `cardId` plus a **full** attribute map = main values ∪ derived values (rules and UI then use the same attribute keys as today’s model, without requiring rank/suit globally).
- **JSON on disk:** To avoid repeating identical `CardSchema` blobs, serialized specs may use a **schema registry** (`Map<String, CardSchema>` at file root) and reference `schemaId` from `CardPrototype`; the logical API remains “prototype holds schema + main values.”
- **Validation:** The compiler checks: every `mainAttributeNames()` key exists on each `CardPrototype`; derivation source keys are mains; every main value used in a prototype appears as a key in relevant `mainValueToDerivedValue` when a derivation applies; `count` ≥ 0. Invalid specs throw `InvalidGameSpecException` with actionable messages.

## Considerations
- We need to decide a small set of required config keys per archetype (Poker/Blackjack/UNO), otherwise authoring will be too unstructured.
- `Map<String,Object>` is flexible, but we will need good validation messages so authors know what to fix.
- **Multi-field derivations:** If a derived attribute depends on several main attributes (not only one), extend the model later (e.g. composite key in the map or additional rule kinds); the single-`sourceMainAttribute` form matches the poker suit → color pattern.

