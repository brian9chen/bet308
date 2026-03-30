# Design Plan

## Project Overview

A JavaFX application that allows users to **play and create** multiple card games (Blackjack, Poker, Uno, and user-defined games). The architecture follows **Model-View-Controller (MVC)** with a data-driven approach — game definitions live in JSON configuration files, and a pluggable rules engine makes adding new games possible without modifying core code.

---

## Guiding Principles

1. **Data-driven games** — Card definitions, deck compositions, rules parameters, and UI layout hints are loaded from JSON, not hardcoded.
2. **Pluggable rules engine** — Every game implements a shared `GameRules` contract. The engine doesn't know what "Blackjack" is; it only knows how to ask a `GameRules` implementation what moves are valid right now.
3. **Explicit state machine** — Game flow is modeled as a finite state machine. The controller advances states; the view reacts to state changes.
4. **Separation of concerns** — The Model has zero knowledge of JavaFX. The View has zero game logic. The Controller mediates.

---

## Repository Layout

```
oogasalad_team02/
├── data/                              # All JSON game definitions (runtime / authoring)
│   ├── cards/
│   │   ├── standard52.json            # Standard 52-card deck definition
│   │   └── uno_cards.json             # Uno card definitions
│   ├── games/
│   │   ├── blackjack.json             # Blackjack rules config
│   │   ├── poker.json                 # Poker rules config
│   │   └── uno.json                   # Uno rules config
│   └── themes/
│       └── default.json               # Visual theme (colors, card back image paths)
│
├── src/
│   ├── main/
│   │   ├── java/oogasalad/            # Production code; root package oogasalad
│   │   │   ├── app/                   # Top-level application shell — scene lifecycle, navigation
│   │   │   │   ├── Main.java          # JavaFX Application subclass; launches stage
│   │   │   │   ├── SceneManager.java  # Owns the Stage; swaps scenes (splash → menu → game → menu)
│   │   │   │   ├── SplashScreen.java  # Animated startup screen (logo, loading)
│   │   │   │   ├── GameSelectView.java        # Browse available games, see descriptions, pick one
│   │   │   │   ├── GameSelectController.java  # Scans data/games/, builds game list, handles selection
│   │   │   │   ├── PlayerSetupView.java       # Configure player count, names, AI toggles before launch
│   │   │   │   └── PlayerSetupController.java # Validates setup, tells SceneManager to start the game
│   │   │   │
│   │   │   ├── model/                 # Pure game logic — no JavaFX imports
│   │   │   │   ├── data/              # Core data objects
│   │   │   │   │   ├── Card.java
│   │   │   │   │   ├── Deck.java
│   │   │   │   │   ├── Hand.java
│   │   │   │   │   └── Pile.java
│   │   │   │   ├── engine/            # Game orchestration
│   │   │   │   │   ├── GameState.java   # Enum: WAITING, DEALING, PLAYER_TURN, etc.
│   │   │   │   │   ├── GameEngine.java  # State machine driver
│   │   │   │   │   └── TurnManager.java # Tracks whose turn it is, turn order
│   │   │   │   ├── player/            # Player abstraction
│   │   │   │   │   ├── Player.java      # Abstract base (name, hand, chips/score)
│   │   │   │   │   ├── HumanPlayer.java # Waits for controller input
│   │   │   │   │   └── AIPlayer.java    # Makes decisions via strategy interface
│   │   │   │   ├── rules/               # Pluggable rules system
│   │   │   │   │   ├── GameRules.java     # Interface contract (see below)
│   │   │   │   │   ├── BlackjackRules.java  # Blackjack implementation
│   │   │   │   │   ├── PokerRules.java      # Poker implementation
│   │   │   │   │   └── UnoRules.java        # Uno implementation
│   │   │   │   └── config/              # JSON parsing and game factory
│   │   │   │       ├── GameConfig.java  # Class for deserialized game JSON
│   │   │   │       ├── CardConfig.java  # Class for deserialized card/deck JSON
│   │   │   │       └── GameFactory.java # Builds a GameEngine from a config path
│   │   │   │
│   │   │   ├── view/                  # In-game JavaFX UI — no game logic
│   │   │   │   ├── GameView.java        # Main game scene; observes state
│   │   │   │   ├── CardView.java        # Visual representation of a single card
│   │   │   │   ├── HandView.java        # Renders a player's hand
│   │   │   │   ├── PileView.java        # Renders a pile (draw, discard, community)
│   │   │   │   ├── TableView.java       # Arranges all piles/hands on the table
│   │   │   │   ├── ActionPanel.java     # Buttons for valid actions (Hit, Stand, etc.)
│   │   │   │   └── ScoreboardView.java  # Displays scores, chip counts, round info
│   │   │   │
│   │   │   ├── controller/            # In-game controller — mediates Model and View
│   │   │   │   ├── GameController.java  # Receives UI events, calls engine, updates view
│   │   │   │   └── ActionHandler.java   # Maps UI button clicks to model actions
│   │   │   │
│   │   │   └── util/                  # Shared utilities
│   │   │       ├── JSONLoader.java    # Generic JSON file reader (wraps Gson/Jackson)
│   │   │       ├── Observable.java    # Lightweight observer pattern (or use PropertyChangeSupport)
│   │   │       └── ResourcePaths.java # Centralized paths to data/ and assets/
│   │   │
│   │   └── resources/                 # Classpath assets (JavaFX CSS, images); sibling of main/java
│   │       ├── css/
│   │       │   └── game.css
│   │       └── images/
│   │           ├── cardbacks/
│   │           └── icons/
│   │
│   └── test/
│       └── java/
│           ├── oogasalad/             # Mirrors main/java/oogasalad; *Test.java per type
│           │   ├── app/               # e.g. MainTest.java, SceneManagerTest.java, …
│           │   ├── model/
│           │   │   ├── data/          # e.g. DeckTest.java, CardTest.java, …
│           │   │   ├── engine/      # e.g. GameEngineTest.java, GameStateTest.java, …
│           │   │   ├── player/
│           │   │   ├── rules/         # e.g. BlackjackRulesTest.java, …
│           │   │   └── config/
│           │   ├── view/
│           │   ├── controller/        # e.g. GameControllerTest.java, ActionHandlerTest.java
│           │   └── util/
│           └── util/                  # Shared test helpers (e.g. DukeApplicationTest for TestFX)
│
└── README.md
```

---

## Core Model Layer

### Card

The atomic unit. A Card is immutable once created.

| Field | Type | Purpose |
|---|---|---|
| `suit` | `String` | "Hearts", "Spades", or custom ("Red", "Blue" for Uno) |
| `rank` | `String` | "Ace", "King", "7", "Skip", "Draw Two" |
| `value` | `int` | Numeric value for scoring (context-dependent) |
| `faceUp` | `boolean` | Whether the card is visible |
| `attributes` | `Map<String, Object>` | Extensible bucket for game-specific data (e.g., `"action": "reverse"` for Uno) |

Cards are created by the config loader from JSON, not by constructors scattered across the codebase.

### Deck

A collection of Cards with behaviors. Initialized from a JSON card definition.

Key methods: `shuffle()`, `draw()`, `drawMultiple(n)`, `peek()`, `remaining()`, `reset()`.

A single game may use multiple Deck instances (e.g., Blackjack shoe = 6 decks combined).

### Hand

A player's held cards. Thin wrapper around a list with convenience methods.

Key methods: `addCard(card)`, `removeCard(card)`, `getCards()`, `size()`, `clear()`, `sort(comparator)`.

### Pile

Any positioned group of cards on the table that isn't a player's hand. Each pile has a **name** (used by the rules engine to reference it) and **behavioral rules** defined in config:

- `drawPile` — face-down, draw from top
- `discardPile` — face-up, place on top
- `communityCards` — face-up, visible to all (Poker)
- `splitHand` — face-up, player-owned (Blackjack split)

Piles are configured per-game in the JSON file so different games can define whatever table layout they need.

---

## Rules Engine

### GameRules Interface

This is the central abstraction that makes the system extensible. Every game implements this contract:

```
GameRules
├── getValidActions(gameEngine)      → List<Action>    // What can the current player do right now?
├── executeAction(action, engine)    → void            // Perform the action, mutate state
├── evaluateHand(hand)               → int             // Score a hand
├── checkWinCondition(engine)        → WinResult        // Is the game/round over? Who won?
├── getInitialState()                → GameState        // What state does the game start in?
├── getNextState(currentState, event)→ GameState        // State transition function
├── getDealPattern()                 → DealPattern      // How many cards, to whom, face up/down
├── getPlayerCount()                 → Range<Integer>   // Min/max players
└── configure(GameConfig)            → void             // Initialize from JSON parameters
```

**Why this works for extensibility:** Adding a new game means writing one new class that implements `GameRules` and one new JSON file. Nothing else in the system changes. The engine doesn't know what game it's running — it just asks the rules what to do.

### Action

A simple object representing something a player can do: `HIT`, `STAND`, `DOUBLE_DOWN`, `FOLD`, `RAISE`, `PLAY_CARD`, `DRAW_CARD`, `CALL_UNO`, etc. Actions are defined as strings in the JSON config and the rules engine validates which ones are legal at any given moment.

### WinResult

Returned by `checkWinCondition`. Contains: whether the round/game is over, the winning player(s), payout/scoring information, and a reason string (e.g., "Dealer busts", "Royal Flush").

---

## State Machine

Every card game is modeled as a finite state machine. The `GameEngine` holds the current `GameState` and transitions are governed by the `GameRules`.

### GameState Enum (core states)

```
WAITING         → Game not yet started; lobby/setup phase
DEALING         → Cards are being dealt according to DealPattern
PLAYER_TURN     → Active player is choosing an action
RESOLVING       → An action is being resolved (e.g., dealer draws in Blackjack)
ROUND_OVER      → Round complete; scoring, payouts
GAME_OVER       → No more rounds; final results
```

Games can define **sub-states** via their config (e.g., Poker needs `BETTING_ROUND`, `FLOP`, `TURN`, `RIVER`). These are handled by the rules implementation internally while the engine sees the broader states above.

### GameEngine

The engine is game-agnostic. Its responsibilities:

1. Hold all shared state: players, deck(s), piles, current state, current player index, round number.
2. Advance the state machine by consulting `GameRules.getNextState()`.
3. Notify observers (the Controller) when state changes.
4. Delegate all game-specific logic to the `GameRules` implementation.

The engine uses the **Observer pattern** — the Controller subscribes to state change events and updates the View accordingly.

---

## Controller Layer

### GameController

The main coordinator. It:

1. **Receives UI events** from the View (button clicks, card selections).
2. **Translates them into Actions** and passes them to `GameEngine`.
3. **Listens for state changes** from the engine and calls the appropriate View update methods.
4. **Manages the action panel** — after each state change, it asks the rules engine for valid actions and tells the View which buttons to show/hide.

The controller never contains game-specific logic. It doesn't know what "Hit" means — it just passes the action string to the engine and reacts to the resulting state change.

### MenuController

Handles the pre-game flow: listing available games (by scanning `data/games/`), configuring player count, starting a new game by passing the selected JSON path to `GameFactory`.

---

## View Layer

### Key Principle: The View Reacts to State

The View never decides what to show based on game logic. Instead, the Controller tells it:

- "Render this card at this position, face up/down."
- "Show these action buttons: [Hit, Stand, Double Down]."
- "Display this score. Highlight this player as active."
- "Animate a card moving from the deck to player 2's hand."

### TableView

The central canvas. It receives a **table layout** from the game config (JSON describes where the draw pile sits, where each player's hand goes, where community cards appear) and positions `PileView` and `HandView` components accordingly. This means Blackjack's semicircle layout, Poker's oval with community center, and Uno's single-pile layout are all driven by data.

### ActionPanel

A dynamic button bar. After each state transition, the Controller passes in a list of valid `Action` strings and the panel renders the corresponding buttons. No hardcoded "Hit" button — the panel is entirely generated from what the rules engine says is legal.

---

## Data Files (JSON)

### Card Definition (`data/cards/standard52.json`)

```json
{
  "deckName": "Standard 52",
  "cards": [
    { "suit": "Hearts", "rank": "Ace", "value": 11 },
    { "suit": "Hearts", "rank": "2", "value": 2 },
    ...
  ]
}
```

### Game Definition (`data/games/blackjack.json`)

```json
{
  "gameName": "Blackjack",
  "rulesClass": "model.rules.blackjack.BlackjackRules",
  "deckSource": "cards/standard52.json",
  "deckCount": 6,
  "players": { "min": 1, "max": 7 },
  "parameters": {
    "blackjackPayout": 1.5,
    "dealerStandsOn": 17,
    "allowSplit": true,
    "allowDoubleDown": true
  },
  "dealPattern": {
    "rounds": 2,
    "perPlayer": 1,
    "perDealer": 1,
    "dealerFaceDown": [1]
  },
  "piles": [
    { "name": "shoe", "type": "drawPile" },
    { "name": "discard", "type": "discardPile" }
  ],
  "tableLayout": {
    "style": "semicircle",
    "dealerPosition": "top-center"
  }
}
```

This structure means new games can be added with a new JSON file and a new `GameRules` implementation. The `rulesClass` field tells the `GameFactory` which class to instantiate via reflection.

---

## Data Flow Summary

```
User clicks "Hit"
     │
     ▼
ActionPanel (View) ──fires event──► GameController
     │
     ▼
GameController calls ──► gameEngine.submitAction("HIT")
     │
     ▼
GameEngine delegates ──► rules.executeAction("HIT", engine)
     │
     ▼
BlackjackRules draws a card, updates hand, checks bust
     │
     ▼
GameEngine transitions state, notifies observers
     │
     ▼
GameController receives state change ──► Updates View
     │
     ▼
View re-renders: new card appears, score updates, buttons refresh
```

---

## Extension Path: Adding a New Game

To add a completely new card game (e.g., Go Fish):

1. **Create card JSON** (if it uses a non-standard deck) → `data/cards/gofish_cards.json`
2. **Create game JSON** → `data/games/gofish.json` with rules parameters, deal pattern, pile definitions, and table layout.
3. **Implement `GameRules`** → `GoFishRules.java` implementing the interface. Define valid actions, win conditions, deal patterns, and state transitions.
4. **Done.** The engine, controller, and view all work without modification. The menu auto-discovers the new game from the `data/games/` directory.

No new controllers. No new views. No refactoring.

---

## Extension Path: User-Created Games

Because games are data-driven, a future "Game Creator" mode could provide a UI that lets users:

- Choose a base deck or define custom cards.
- Set parameters (hand size, deal pattern, win condition type).
- Define actions and when they're valid via a simplified rule builder.
- Export everything as a JSON file that drops into `data/games/`.

For truly custom logic beyond what config can express, a scripting integration (e.g., embedding a Groovy or JavaScript engine) could allow user-written rule snippets in the JSON.

---

## Testing Strategy

Because the model has zero JavaFX dependencies, all game logic is testable with plain JUnit:

- **DeckTest** — shuffle randomness, draw correctness, reset behavior.
- **BlackjackRulesTest** — hand evaluation (hard/soft aces), valid actions per state, dealer logic, bust detection, payout calculation.
- **GameEngineTest** — state transitions fire correctly, observers notified, invalid actions rejected.
- **GameFactoryTest** — JSON loads correctly, missing fields produce clear errors, reflection instantiates the right rules class.

View testing can use TestFX for UI interaction verification, but the bulk of correctness lives in model tests.

---

## Key Dependencies

| Dependency | Purpose |
|---|---|
| JavaFX | UI framework |
| Gson or Jackson | JSON parsing for game/card configs |
| JUnit 5 | Testing |
| TestFX | UI testing (optional) |

---

## Summary

The architecture rests on three pillars: a **data model** (Card, Deck, Hand, Pile) that represents what exists, a **rules engine** (`GameRules` interface) that defines what's allowed, and a **state machine** (`GameEngine` + `GameState`) that tracks what's happening. The MVC pattern keeps these cleanly separated from the JavaFX view layer, and the data-driven JSON approach means new games are a config file and a single class — not a codebase refactor.
