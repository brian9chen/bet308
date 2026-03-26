# Declarative Game Rules (Actions)

## Overview

This API describes a **data-driven** way to define player moves and automated rule steps for card games. It is intended to **complement or eventually back** the imperative `GameRules` contract in [`game-rules.md`](game-rules.md): the engine still calls `validateAction` / `applyAction` / `resolveRound`, but a **generic interpreter** can implement those methods by evaluating **conditions** and applying **effects** from authored definitions.

Goals:
- **Authoring-friendly**: each player-facing move is an `ActionDefinition` (id, display metadata, when it is legal, what it does).
- **Composable**: complex moves (e.g. split, double down, insurance in blackjack) are **ordered lists** of primitive **effects**, not new hard-coded engine paths.
- **Deck-agnostic**: conditions and effects refer to **zones**, **hand ids**, and **card attributes** configured per game—not a fixed rank/suit model.

High-level flow:
1. **Compile** `GameSpec` (authoring) into a `CompiledRuleSet` containing `ActionDefinition`s and optional phase hooks.
2. **Validate** a `GameAction` by matching its **action id** to an `ActionDefinition` and evaluating its `ConditionExpression`.
3. **Apply** by running the definition’s `List<ActionEffect>` in order inside a **single transactional** rules execution (rollback on failure).

The imperative [`GameRules`](game-rules.md) interface remains the boundary the **Game Engine** uses; a `DeclarativeGameRules` (or `RuleInterpreter`) can implement `GameRules` by delegating to this model.

## Concept map

| Concept | Role |
|--------|------|
| `ActionDefinition` | One authored move: **when** (conditions) + **then** (effects). |
| `ConditionExpression` | Tree combining **AND** / **OR** / **NOT** over `ActionCondition` leaves. |
| `ActionCondition` | Boolean predicate over **game + player + hand + pending action** context. |
| `ActionEffect` | Primitive state change (draw, bet, reveal, move card, create hand, …). |

---

## Classes

```java
package oogasalad.api.rules;

import oogasalad.api.model.GameAction;
import oogasalad.api.model.GameState;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Authorable description of a single move the player (or automation) can attempt.
 *
 * {@code actionId} is the stable key: it should align with {@link GameAction} payloads
 * (e.g. serialized {@code type} or a dedicated {@code actionId} field if the model evolves).
 */
interface ActionDefinition {
    /** Stable identifier, e.g. "HIT", "STAND", "SPLIT", "DOUBLE_DOWN", "INSURANCE". */
    String actionId();

    /** Optional grouping for authoring/UI (tabs, priority). */
    Optional<String> category();

    /** When this action is offered and legal. */
    ConditionExpression when();

    /** Ordered primitive effects; executed atomically after validation. */
    List<ActionEffect> effects();

    /**
     * Optional UI hint: if true, authoring may hide this move when {@code when} is false
     * instead of showing disabled (product decision).
     */
    default boolean hideWhenUnavailable() {
        return false;
    }
}

/**
 * Boolean expression tree for legality checks.
 *
 * Using an explicit tree avoids ambiguity from flat "lists of conditions with AND/OR between pairs".
 */
sealed interface ConditionExpression permits ConditionAllOf, ConditionAnyOf, ConditionNot, ConditionLeaf {
}

/** Logical AND: all children must hold. */
record ConditionAllOf(List<ConditionExpression> children) implements ConditionExpression {}

/** Logical OR: any child holds. */
record ConditionAnyOf(List<ConditionExpression> children) implements ConditionExpression {}

/** Logical NOT: child must not hold. */
record ConditionNot(ConditionExpression child) implements ConditionExpression {}

/** Leaf: delegate to a registered {@link ActionCondition} implementation. */
record ConditionLeaf(String conditionKind, Map<String, Object> parameters) implements ConditionExpression {}

/**
 * Pluggable predicate evaluated against {@link RuleEvaluationContext}.
 *
 * Implementations are registered by {@code conditionKind} (e.g. "phaseIs", "handCardCountGte").
 * Parameters are JSON-friendly values from authoring (zone names, attribute keys, thresholds).
 */
interface ActionCondition {
    String conditionKind();

    boolean test(RuleEvaluationContext ctx, Map<String, Object> parameters);
}

/**
 * Pluggable state transition executed by the rules runtime.
 *
 * Implementations are registered by {@code effectKind}.
 */
interface ActionEffect {
    String effectKind();

    Map<String, Object> parameters();

    /**
     * Perform this effect. Implementations use {@link RulesExecutionContext} helpers only.
     *
     * @throws RulesExecutionException if the effect cannot be applied (invalid parameters or state).
     */
    void apply(RulesExecutionContext exec, RuleEvaluationContext eval) throws RulesExecutionException;
}

/**
 * Read-only (or snapshot) view used to evaluate conditions and resolve parameter placeholders.
 *
 * Must include enough to evaluate legality without mutating state.
 */
interface RuleEvaluationContext {
    GameState state();

    /** Acting player from the pending {@link GameAction}. */
    String actorPlayerId();

    /** Target hand when applicable (split, hit on a specific hand). */
    Optional<String> targetHandId();

    /** The request being validated or applied. */
    GameAction pendingAction();

    /** Resolved rules parameters from {@link RulesConfig}. */
    Map<String, Object> rulesParameters();
}

/**
 * Bundle of authored definitions plus optional metadata for the interpreter.
 */
interface CompiledRuleSet {
    String gameId();

    Map<String, ActionDefinition> actionsById();

    /**
     * Optional ordered effects run by {@code resolveRound} or dealer automation
     * (e.g. reveal hole card, dealer hit until stand).
     */
    Optional<RoundResolutionPlan> roundResolution();
}

/**
 * Describes non-player-driven resolution steps; keeps dealer/payout logic data-driven where possible.
 */
interface RoundResolutionPlan {
    List<ActionEffect> dealerRevealEffects();

    /** Repeated until a condition holds, or cap iterations (house rules). */
    Optional<DealerDrawLoop> dealerDrawLoop();

    List<ActionEffect> settlementEffects();
}

record DealerDrawLoop(ConditionExpression continueWhile, List<ActionEffect> eachIteration) {}
```

### Declarative rules implementation of `GameRules`

```java
package oogasalad.api.rules;

import oogasalad.api.model.GameAction;
import oogasalad.api.model.GameState;

/**
 * Implements {@link GameRules} by interpreting a {@link CompiledRuleSet}.
 *
 * Construction injects registries mapping {@link ConditionLeaf#conditionKind} and
 * {@link ActionEffect#effectKind} to concrete implementations.
 */
interface DeclarativeGameRulesFactory {
    GameRules create(CompiledRuleSet ruleSet, ConditionInterpreter conditions, EffectInterpreter effects);
}

/**
 * Evaluates {@link ConditionExpression} trees using registered {@link ActionCondition} handlers.
 */
interface ConditionInterpreter {
    boolean evaluate(ConditionExpression expr, RuleEvaluationContext ctx);
}

/**
 * Runs {@link ActionEffect} sequences with transactional semantics.
 */
interface EffectInterpreter {
    void applyAll(List<ActionEffect> effects, RulesExecutionContext exec, RuleEvaluationContext ctx)
        throws RulesExecutionException;
}
```

*(Types `RulesExecutionContext`, `RulesConfig`, and exceptions are as in [`game-rules.md`](game-rules.md). `GameRules` implementor uses `ConditionInterpreter` in `validateAction` and `EffectInterpreter` in `applyAction`.)*

---

## Catalog: common `conditionKind` values (parameters)

Authors pick kinds from a small vocabulary; parameters stay in `Map<String,Object>` for serialization from `GameSpec`.

| `conditionKind` | Typical parameters | Notes |
|-----------------|-------------------|--------|
| `phaseIs` | `phase` (string enum matching `GamePhase`) | |
| `activePlayerIs` | none (uses `actorPlayerId`) or `playerId` | |
| `activeHandMatches` | `handId` or match `pendingAction` target | |
| `handStatusIn` | `statuses` (list) | e.g. `ACTIVE` only for hit |
| `handCardCountGte` / `handCardCountEq` | `handId`, `count` | |
| `zoneCardCountGte` | `zoneName`, `count` | draw pile not empty |
| `handHasPairByAttribute` | `attributeKey` | split without assuming poker ranks |
| `handTotalInRange` | `min`, `max`, `scoringStrategyId` | scoring from `rulesParameters` |
| `dealerUpcardMatches` | predicate params on top visible card attributes | insurance / peek |
| `balanceGte` | `amount` | |
| `mainBetPlaced` | `handId` | |
| `sideBetAllowed` | `maxFractionOfMain` | e.g. insurance half-bet |
| `flagSet` | `path`, `value` | optional generic flags in `PlayerState.attributes()` |

New games add kinds sparingly; prefer composing leaves with **AND/OR** before adding special cases.

---

## Catalog: common `effectKind` values (parameters)

| `effectKind` | Typical parameters | Notes |
|--------------|-------------------|--------|
| `drawCards` | `fromZone`, `toZone`, `count`, `faceUpPolicy` | per-card or all |
| `moveCards` | `fromZone`, `toZone`, `selector` (top N, indices, filter) | |
| `placeBet` | `handId`, `amountSource` (payload vs double main) | |
| `adjustBalance` | `playerId`, `delta` | rare; prefer bet APIs |
| `setHandStatus` | `handId`, `status` | stand, bust, etc. |
| `createHandFromSplit` | `sourceHandId`, `attributeKeyForPair` | creates second hand + moves one card |
| `revealCard` | `zoneName`, `selector` | sets `faceUp` (hole card) |
| `setPendingSideBet` | amount from payload | insurance staging |
| `emitEvent` | `eventType`, payload | optional hook for UI/plugins |
| `advanceTurn` / `setActiveHand` | engine-specific ids | may be engine-owned; document who applies |

**Composed blackjack-style moves** (authoring only—still one `ActionDefinition` each):

- **Double down**: `[placeBet (match main), drawCards (1), setHandStatus (STANDING or resolve bust)]` — exact order and post-draw rules depend on `rulesParameters`.
- **Split**: `[createHandFromSplit, placeBet (match main on new hand), …]`.
- **Insurance**: `[setPendingSideBet]` when dealer shows qualifying upcard; settlement in `RoundResolutionPlan`.

---

## Details

- **Validation**: For incoming `GameAction`, resolve `ActionDefinition` by `actionId`. If missing → invalid. Else `ConditionInterpreter.evaluate(definition.when(), ctx)`. If false → invalid with message from optional diagnostic helper (not required in v1 API).
- **Application**: `EffectInterpreter.applyAll(definition.effects(), …)` inside `applyAction`. All effects succeed or state rolls back (implementation detail of interpreter + `CardOperations` / `BalanceOperations`).
- **Imperative escape hatch**: Games that do not fit the DSL can still provide a hand-written `GameRules` class as in [`game-rules.md`](game-rules.md).
- **`resolveRound`**: Either imperative in the same class or driven by `RoundResolutionPlan` on `CompiledRuleSet`.

## Integration

- **Authoring**: Extend [`GameSpec`](authoring-environment.md) (or nest under `rulesConfig`) with serializable DTOs mirroring `ActionDefinition`, `ConditionExpression` records, and effect `kind + parameters`. `GameSpecCompiler` produces `CompiledRuleSet`.
- **Model**: Prefer `GameAction` carrying an **open-ended action id** aligned with `ActionDefinition.actionId()` (see [`game-model.md`](game-model.md) if `ActionType` enum is relaxed to string ids).
- **Engine**: Unchanged protocol—still depends on `GameRules`; only the implementing class may switch to `DeclarativeGameRules`.

## Considerations

- **Deck agnosticism**: Pair detection, “ten-value,” and naturals should use **`RulesConfig` + attribute keys**, not hardcoded suits/ranks.
- **Termination**: `DealerDrawLoop` and any “repeat while” need a **max iteration** safeguard in the interpreter to avoid infinite loops from mis-authored specs.
- **Security**: Authoring loads effects/conditions by **allowlisted kinds** only; do not deserialize arbitrary class names.

## Relation to [`game-rules.md`](game-rules.md)

| Document | Purpose |
|----------|---------|
| [`game-rules.md`](game-rules.md) | Stable **engine-facing** `GameRules` interface, contexts, exceptions. |
| **This file** | **Authoring/runtime model** for declarative actions (`ActionDefinition`, conditions, effects). |

Implementations may live in the same `oogasalad.api.rules` package; splitting into `rules.declarative` is optional if the team prefers clearer module boundaries.
