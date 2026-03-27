# OOGASalad API Planning Discussion

## Bet308

## Brian Chen, Michael Setji, Ashley Ruan, Andrew Li, Michael Lei, Lydia Jung, Allen Yao, Carrie Hang

## Authoring Environment API

### Description

- Goals
  - Encapsulate authoring internals (GUI forms, validation implementation, JSON wiring) behind a small data contract so frontend authoring and backend compiler teams can work in parallel.
  - Encourage extension by letting external game developers define new deck structures, rules config, and zones without changing engine code.
  - Keep platform-neutral interchange via JSON (`GameSpec`) so tools outside this repo can generate or consume game specs.
- Contract
  - Services
    - Build and validate `GameSpec` from author input.
    - Compile `GameSpec` into `CompiledGame` for runtime loading.
    - Materialize deck entries (`DeckDef`/`CardPrototype`) into concrete runtime cards.
  - Abstractions and their Methods
    - `GameSpec`: `gameId()`, `displayName()`, `archetypeId()`, `rulesConfig()`, `deck()`, `zones()`.
    - `DeckDef` / `CardEntry` / `CardPrototype` / `CardSchema` / `AttributeDerivation`: describe deck composition + derived attributes declaratively.
    - `GameSpecCompiler.compile(GameSpec)` is the active boundary that enforces validity and transforms authoring data into runtime-ready output.
  - Exceptions
    - `InvalidGameSpecException` for missing fields, invalid derivation maps, negative counts, or incompatible schema usage.
  - Immutable / encapsulation notes
    - Treat `GameSpec` and nested definitions as immutable DTO-style payloads at API boundary.
    - Keep compiler internals private; only expose compile result + actionable errors.

## Game Engine API

### Description

- Goals
  - Encapsulate session orchestration (turn gating, phase transitions, event emission) so rules, UI, and plugins evolve independently.
  - Enable parallel work: frontend submits actions and listens to events while backend engine/rules logic changes behind stable interfaces.
  - Support extension to new game types by injecting `GameRules`, `EngineConfig`, and `EventBus`.
- Contract
  - Services
    - Start and run sessions.
    - Process actions with generic checks + rules delegation.
    - Replace state for load/undo and reset rounds.
  - Abstractions and their Methods
    - `GameEngine.startSession(...)` to create a running `GameSession`.
    - `GameSession.processAction(...)`, `resetRound()`, `replaceState(...)`, `state()`, `phase()`.
    - `EngineConfig`, `GameSessionSetup`, `PlayerSeat`, `DealerSpec`, `ActionProcessingResult` for communication.
  - Exceptions
    - Prefer non-throwing action path (`ActionProcessingResult.errorMessage()`); low-level rule errors stay in rules layer.
  - Immutable / encapsulation notes
    - Engine owns mutation; consumers read through `GameState` snapshots/references.
    - Keep UI/framework concerns out of engine to prevent cross-layer coupling.

## Game Model API

### Description

- Goals
  - Provide a single shared language for engine, rules, UI, and persistence.
  - Avoid hardcoded card assumptions (`rank/suit`) by using `cardId + attributes`.
  - Make state rich enough for split hands, hidden cards, outcomes, and history.
- Contract
  - Services
    - Carry authoritative game/session state and action requests.
    - Deliver all data needed by downstream modules (rendering, rules evaluation, persistence).
  - Abstractions and their Methods
    - `GameAction` + `ActionPayload` for requests.
    - `GameState`, `PlayerState`, `HandState`, `CardInstance`, `ZoneState`, `RoundHistoryEntry` for state communication.
    - Enum contracts (`GamePhase`, `ActionType`, `HandStatus`, `ZoneType`, `OutcomeType`) for cross-team consistency.
  - Exceptions
    - None defined here; model remains a pure data contract.
  - Immutable / encapsulation notes
    - Treat model reads as stable contract; restrict writes to engine/rules implementations.
    - `attributes()` maps are extensibility points; schema validation belongs to authoring/rules, not UI.

## Game Rules API (Imperative)

### Description

- Goals
  - Encapsulate game-specific behavior so engine remains generic.
  - Allow independent development of rulesets (blackjack, poker, UNO, custom) using one engine.
  - Support change via config (`RulesConfig`) instead of engine rewrites.
- Contract
  - Services
    - Setup deck/state for a ruleset.
    - Validate actions and apply legal actions.
    - Resolve end-of-round dealer/payout logic.
  - Abstractions and their Methods
    - `GameRules`: `setupDeck(...)`, `validateAction(...)`, `applyAction(...)`, `resolveRound(...)`.
    - `RulesSetupContext` and `RulesExecutionContext` provide active capabilities (`cardOps`, `balanceOps`, `eventBus`, randomness) rather than raw data dumps.
    - `ValidationResult` communicates user-facing legality messages.
  - Exceptions
    - `RulesSetupException`, `RulesValidationException`, `RulesExecutionException`.
  - Immutable / encapsulation notes
    - Rules consume `GameState` contract; engine decides when rules are invoked.
    - Keep deck semantics configurable to preserve custom-card support.

## Declarative Game Rules API (ActionDefinition/Condition/Effect)

### Description

- Goals
  - Encapsulate rule implementation details behind a data-driven DSL that external developers can extend without editing engine internals.
  - Support composable actions (e.g., split = create hand + move card + place bet) and boolean legality logic (`AND`/`OR`/`NOT`).
  - Bridge authoring and runtime: authored JSON definitions compile to executable rule sets.
- Contract
  - Services
    - Define legal actions with `ActionDefinition.when()` and `effects()`.
    - Evaluate condition trees for validation.
    - Execute effect sequences transactionally.
    - Optionally drive round-resolution automation.
  - Abstractions and their Methods
    - `ActionDefinition`, `ConditionExpression`, `ActionCondition`, `ActionEffect`, `RuleEvaluationContext`.
    - `CompiledRuleSet` and `RoundResolutionPlan` as compiled communication objects.
    - `ConditionInterpreter.evaluate(...)` and `EffectInterpreter.applyAll(...)` as active execution boundaries.
  - Exceptions
    - `RulesExecutionException` for effect failures; invalid/missing action definitions map to validation failures.
  - Immutable / encapsulation notes
    - Definitions should be immutable after compilation.
    - Use allowlisted `conditionKind`/`effectKind` registries to isolate runtime from arbitrary code injection.

## Player Runtime API

### Description

- Goals
  - Encapsulate UI input handling and intent mapping so JavaFX controls can change without touching engine/rules logic.
  - Let frontend and backend teams iterate independently through a stable action submission gateway.
  - Keep player interaction active: local draft state + immediate acknowledgements.
- Contract
  - Services
    - Manage local betting draft.
    - Translate intents (buttons/hotkeys/accessibility) into `GameAction`.
    - Submit actions and return acceptance/error feedback.
  - Abstractions and their Methods
    - `PlayerSessionController.handle(Intent)` as main active coordinator.
    - `BetDraftController` (`setPendingAmount`, `increase`, `decrease`, `snapshot`) for local validation.
    - `GameEngineGateway.submit(...)` and `ActionAcknowledgement` for backend communication.
  - Exceptions
    - `PlayerInputException` for invalid/malformed user input before engine submission.
  - Immutable / encapsulation notes
    - `Intent` and `BetDraft` snapshots should be treated as immutable payloads.
    - Runtime logic should not mutate authoritative game state directly.

## Persistence & Navigation API

### Description

- Goals
  - Encapsulate serialization and restoration details so game logic remains independent of file format/version changes.
  - Support reliable save/load/undo and rules-document retrieval without exposing storage internals.
  - Enable independent development of UI file I/O and backend serializers.
- Contract
  - Services
    - Serialize/restore `GameState`.
    - Manage undo snapshots.
    - Restore state into active sessions.
    - Load per-game rules markdown.
  - Abstractions and their Methods
    - `StateSerializer.serialize(...)` / `restore(...)`.
    - `UndoStack.push/pop/canUndo`.
    - `GameStateRestorationService.restoreToSession(...)`.
    - `RulesDocumentProvider.loadRulesMarkdown(...)`.
    - `SerializedState` (json + schemaVersion) and `GameStateSnapshot` as communication objects.
  - Exceptions
    - `SerializationException`, `NoUndoAvailableException`, `ResourceNotFoundException`.
  - Immutable / encapsulation notes
    - Serialized payloads and snapshots should be immutable value objects.
    - Schema versioning isolates runtime from storage evolution.

## Plugin & Event API

### Description

- Goals
  - Decouple producers (engine/rules) from consumers (UI/plugins/analytics) for parallel, independent feature development.
  - Allow external developers to add plugins/games via registration and event subscriptions.
  - Keep extension Open/Closed: add features by publishing new events or registering new game ids.
- Contract
  - Services
    - Publish/subscribe game events.
    - Attach plugins to sessions.
    - Register and discover game rules factories.
  - Abstractions and their Methods
    - `EventBus.publish(...)` / `subscribe(...)`, `GameEvent`, `EventListener`, `EventSubscription`.
    - `GamePlugin.onAttach(PluginContext)` and `PluginContext` accessors.
    - `GameRegistry.register(...)`, `listGameIds()`, `getFactory(...)`.
  - Exceptions
    - `UnknownGameException` for invalid game ids in registry-dependent flows.
  - Immutable / encapsulation notes
    - Event payloads should be treated as immutable by listeners.
    - Event keys should be standardized constants to avoid runtime typo coupling.

## UI Rendering API

### Description

- Goals
  - Encapsulate rendering/animation implementation details behind view interfaces so model/engine remain UI-framework agnostic.
  - Support varied frontends and custom card assets without changing core game logic.
  - Keep interaction active by responding to events/phases, not polling raw internals.
- Contract
  - Services
    - Bind UI to running sessions/events.
    - Render zones/cards and refresh from model changes.
    - Handle animations, action enablement, and card image resolution.
  - Abstractions and their Methods
    - `TableUiAdapter.bind(...)`, `renderInitialLayout(...)`, `refreshFromModel(...)`, `onPhaseChanged(...)`.
    - `ZoneViewFactory`, `ZoneView`, `CardView`, `CardImageResolver`, `ImageSource`, `AnimationController`, `ActionEnablementController`.
  - Exceptions
    - No checked exceptions in interface; implementations should fail gracefully and emit diagnostics/events.
  - Immutable / encapsulation notes
    - UI reads model state and emits intents/actions; no rules logic in rendering.
    - `CardInstance` attributes enable custom decks while keeping rendering decoupled from card semantics.

