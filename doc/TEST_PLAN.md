# Test plan

**Sprint 1 product goal:** An **end-to-end Blackjack** session in a **working** state (load from **JSON** or bundled spec, play full rounds through the engine and UI). Scenarios below target that demo first; see `doc/SPRINT_MILESTONES.md`.

## Strategies for testable APIs

We discussed at least two concrete strategies so behavior can be verified without a full UI or saved files:

1. **Small classes and methods (SRP)**  
   Validation, mutation, and phase changes live in narrow methods with explicit inputs and outputs (e.g. validate vs. apply). That lets tests call a single method with a constructed state and assert on return values or **`GameState`** snapshots instead of driving the whole app.

2. **Interfaces and test doubles**  
   **`GameState`**, **`GameRules`**, **`RandomSource`**, and **`GameEngineGateway`** are expressed as boundaries we can **fake or stub**: fixed hands, fixed RNG seeds, or mock **`EventBus`** listeners. That supports **ZOMBIES**-style tests (below) without loading **JSON** unless the scenario is specifically about persistence.

3. **Exceptions and result objects**  
   Sad paths return **`ValidationResult`** / **`ActionProcessingResult`** or throw documented exceptions (**`RulesExecutionException`**, **`SerializationException`**, etc.) so tests assert **failure mode** precisely instead of inferring from logging.

4. **Deterministic randomness**  
   Injecting a **`RandomSource`** makes shuffle and cut-card positions reproducible for golden-path and boundary tests.

## Scenario framework (ZOMBIES)

We use **ZOMBIES** as a checklist when writing cases: **Z**ero, **O**ne, **M**any, **B**oundaries, **I**nterfaces, **E**xceptions, **S**imple scenarios. Each member’s scenarios below include at least one **sad** (error) path.

Illustrative patterns:

| Kind | Example | Expected |
|------|---------|----------|
| Happy | Player draws; **`HandState.cards()`** grows by one | Rule + state agree; event or return indicates success |
| Sad | Draw from empty draw zone | Validation fails or **`RulesExecutionException`** / engine rejects |
| Boundary | Hand value hits exact win threshold | Phase becomes **`ROUND_RESOLVED`** (or equivalent) |

---

## API test scenarios by teammate

Each block has **four** scenarios: at least one **sad** path marked *(sad)*.

### Carrie Hang — setup and session start

| # | Scenario | Steps | Expected outcome | Design support |
|---|----------|--------|------------------|----------------|
| C1 | Happy: start **Blackjack** from valid JSON | Compile spec → **`GameEngine.startSession`** with seats + dealer | **`GamePhase`** is **`BETTING`** or first playable phase; draw zone has cards; **`roundNumber`** initialized | **`GameSessionSetup`**, **`GameEngine`**, **`GameRules.setupDeck`**
| C2 | *(sad)* Missing **gameId** in spec | **`GameSpecCompiler.compile`** with empty **gameId** | **`InvalidGameSpecException`** (or validation error message); no session created | **`GameSpecCompiler`**, **`InvalidGameSpecException`**
| C3 | Boundary: max human players | Request **`maxHumanPlayers()`** seats + one extra in UI layer | Engine or setup rejects extra seat before **`startSession`** | **`EngineConfig.maxHumanPlayers()`**, setup validation
| C4 | Zero: new round after complete exhausted deck | **`resetRound`** when rules declare deck exhausted | Clean hands/zones per rules; phase returns to betting or end-of-game per config | **`GameSession.resetRound()`**, rules hook

### Andrew Li — betting and chips

| # | Scenario | Steps | Expected outcome | Design support |
|---|----------|--------|------------------|----------------|
| A1 | Happy: commit bet within balance | **`BetDraftController`** set amount → **`PLACE_BET`** action | **`ValidationResult.valid()`**; **`HandState.betAmount()`** updated | **`PlayerSessionController`**, **`GameRules.validateAction`**
| A2 | *(sad)* Bet exceeds balance | **`PLACE_BET`** with amount > **`PlayerState.balance()`** | Rejected; **`errorMessage`** optional; balance unchanged | **`ValidationResult`**, **`ActionProcessingResult`**
| A3 | Boundary: bet equals table minimum | Amount = configured minimum | Accepted | **`RulesConfig`** parameters in rules
| A4 | One: double down charges twice base bet | **`DOUBLE_DOWN`** when two cards | Extra stake deducted if rules allow; single card dealt | **`ActionType`**, **`GameRules.applyAction`**

### Michael Setji — player actions (hit / stand / split path)

| # | Scenario | Steps | Expected outcome | Design support |
|---|----------|--------|------------------|----------------|
| M1 | Happy: hit adds one card | **`HIT`** on active hand | **`cards()`** size +1; value recomputed | **`GameRules.applyAction`**, **`HandState`**
| M2 | *(sad)* Hit when not active hand | **`HIT`** from wrong **`playerId`** | Engine rejects before rules; **`accepted()`** false or invalid-action event | **`GameSession.processAction`**, turn gating
| M3 | Boundary: hit to exactly 21 | Sequence of hits | Hand **`status`** reflects stand/blackjack per rules; turn advances | **`HandStatus`**, rules
| M4 | Many: play split hands in order | **`SPLIT`** then complete first hand | **`activeHandId`** advances to second hand | **`GameState.activeHandId()`**

### Brian Chen — dealer and resolution

| # | Scenario | Steps | Expected outcome | Design support |
|---|----------|--------|------------------|----------------|
| B1 | Happy: dealer reveals hole card | Enter **`DEALER_TURN`**; reveal action/event | Hole **`CardInstance.faceUp()`** true in state | Model + UI contract; rules transition
| B2 | *(sad)* Resolve before all players stood | Early **`resolveRound`** call | **`RulesExecutionException`** or invalid validation | **`GameRules.resolveRound`**
| B3 | Boundary: soft 17 rule | Dealer at soft 17 with “hit soft 17” on | Dealer draws once more when rules demand | **`RulesConfig`**, dealer loop in rules
| B4 | Zero net: push | Player total equals dealer; neither bust | **`OutcomeType.PUSH`**, **`netChipDelta`** 0 | **`RoundHistoryEntry`**, **`applyAction(RESOLVE)`**

### Ashley Ruan — rendering adapter

| # | Scenario | Steps | Expected outcome | Design support |
|---|----------|--------|------------------|----------------|
| AS1 | Happy: face-up card resolves image | **`refreshFromModel`** with **`cardId`** + attributes | **`CardImageResolver.resolveFaceUp`** returns source; view updated | **`TableUiAdapter`**, **`CardImageResolver`**
| AS2 | *(sad)* Unknown **cardId** | Resolver given missing asset | Empty **`Optional`** or fallback path; no uncaught N/A in adapter tests | **`CardImageResolver`**, tests on **`ImageSource`**
| AS3 | Boundary: many cards in hand | Fan layout with >5 cards | Overlap scales; all instances visible per contract | **`ZoneView`**, layout hints
| AS4 | Phase change disables controls | **`onPhaseChanged(DEALER_TURN)`** | Hit/stand disabled in **`ActionEnablementController`** | **`TableUiAdapter.onPhaseChanged`**, **`ActionEnablementController`**

### Lydia Jung — persistence and undo

| # | Scenario | Steps | Expected outcome | Design support |
|---|----------|--------|------------------|----------------|
| L1 | Happy: round-trip save | **`serialize`** → **`restore`** | Restored **`GameState`** equals pre-image on compared fields | **`StateSerializer`**, **`SerializedState`**
| L2 | *(sad)* Wrong schema version | **`restore`** with mismatched **`schemaVersion()`** | **`SerializationException`** | **`SerializedState.schemaVersion()`**
| L3 | Boundary: undo disabled at stack bottom | **`pop`** when empty | **`NoUndoAvailableException`** or **`canUndo()`** false | **`UndoStack`**
| L4 | Engine continues session after restore | **`restoreToSession`** then **`processAction`** | Phase and **`activePlayerId`** consistent | **`GameStateRestorationService`**, **`GameSession.replaceState`**

### Michael Lei — rules registration and custom deck

| # | Scenario | Steps | Expected outcome | Design support |
|---|----------|--------|------------------|----------------|
| ML1 | Happy: register **Blackjack** rules | **`GameRegistry.register("BLACKJACK", factory)`** then **`listGameIds()`** | Contains **BLACKJACK** (or team’s chosen id) | **`GameRegistry`**, **`GameRulesFactory`**
| ML2 | *(sad)* **`getFactory`** unknown id | **`getFactory("MISSING")`** | **`Optional.empty()`** or **`UnknownGameException`** when loading | **`GameRegistry.getFactory`**
| ML3 | Custom deck: non-rank attributes | **`setupDeck`** builds 108 attribute-only cards | Zones contain expected count | **`RulesSetupContext`**, **`CardInstance.attributes()`**
| ML4 | Validation rejects illegal **`GameAction`** | **`validateAction`** with wrong **`ActionType`** for phase | **`ValidationResult.valid()`** false with message | **`GameRules.validateAction`**

### Allen Yao — seats, bots, turn order

| # | Scenario | Steps | Expected outcome | Design support |
|---|----------|--------|------------------|----------------|
| AL1 | Happy: add human seat | Lobby adds **`PlayerSeat`**; **`startSession`** | **`GameState.players()`** size matches | **`GameSessionSetup.humanSeats()`**
| AL2 | *(sad)* Out-of-turn **`processAction`** | Non-active **`playerId`** submits **HIT** | Rejected at engine; optional **`INVALID_ACTION`** event | **`GameSession.processAction`**, **`EventBus`**
| AL3 | Bot chooses action | Strategy returns **`GameAction`**; gateway submits | Action applied like human within delay policy | Strategy seam (tests use fake strategy)
| AL4 | Remove player between rounds | **`removePlayer`** between **`ROUND_RESOLVED`** and next deal | Seat removed; ordering consistent | Engine/session policy (tests assert **`players()`**)

### Larry (LLM teammate) — automation and regression

| # | Scenario | Steps | Expected outcome | Design support |
|---|----------|--------|------------------|----------------|
| LR1 | Happy: JUnit on **`validateAction`** table | Parameterized types × states | All expected valid/invalid tuples match | Small rule helpers, **`ValidationResult`**
| LR2 | *(sad)* Contract test: null payload where forbidden | Pass **`Optional.empty()`** where rules require amount | Failure path documented | Defensive tests on **`ActionPayload`**
| LR3 | Golden RNG | Fixed **`RandomSource`** sequence | Deterministic shuffle order for snapshot assert | **`RandomSource`** injection
| LR4 | Regression: event published on round end | Listener subscribed to **`ROUND_ENDED`** | Exactly one event per resolution path | **`EventBus.subscribe`**, fake listener

---

## Note on evolving games

**Sprint 1** is **Blackjack E2E**; **Sprint 2** expands tests to **all shipped games** in the player; **Sprint 3** adds **authoring** (invalid **GameSpec**, compile errors) and **extension** tests (e.g. **networked** sad paths: disconnect, stale action). See `doc/SPRINT_MILESTONES.md`.
