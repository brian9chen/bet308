# OOGASalad Agile Plan Discussion
## Bet308
## Brian Chen, Michael Setji, Ashley Ruan, Andrew Li, Michael Lei, Lydia Jung, Allen Yao, Carrie Hang


### Backlog (Feature Requirements)

 * Feature 1: Core Domain Model

   * Use Case 1: A player draws a card from the deck — Card, Deck, and Hand objects interact correctly

   * Use Case 2: Cards are dealt face-down to all players at game start and flipped on player action

   * Use Case 3: A Pile (draw, discard, community) can receive and release cards between turns

   * Use Case 4: Player score and hand state persist correctly across multiple rounds


 * Feature 2: Rules Engine & Built-in Games

   * Use Case 1: Blackjack — player hits or stands, bust is detected, dealer plays, winner is resolved

   * Use Case 2: Blackjack — player is dealt 21 on initial deal and game immediately resolves as a win

   * Use Case 3: Go Fish — player asks for a rank, opponent responds, books are scored correctly

   * Use Case 4: Invalid move is rejected by the rules engine without corrupting game state


 * Feature 3: JavaFX UI — Game Table & Lobby

   * Use Case 1: Player sees their hand rendered as fanned cards on the game table

   * Use Case 2: Card is animated sliding from deck to player hand when drawn

   * Use Case 3: Player selects a game from the lobby and is taken to the game table with correct layout

   * Use Case 4: Game-over screen displays winner and offers rematch or return to lobby


 * Feature 4: Game Authoring Environment

   * Use Case 1: User opens Blackjack template, sets target score to 18, saves as a new named variant

   * Use Case 2: User customises card face values in a deck and the rules engine uses updated values

   * Use Case 3: User-saved variant appears in the lobby game selection list and launches correctly

   * Use Case 4: Invalid configuration (e.g. target score below minimum) is caught with an error message


 * Feature 5: Persistence & Configuration

   * Use Case 1: User-authored game variant is serialised to JSON and reloaded correctly on next launch

   * Use Case 2: In-progress game state is saved and restored after the application is closed

   * Use Case 3: Default built-in game configs are loaded from bundled JSON at startup


### Sprint 1

 * Brian Chen (Domain)
   * Implement Card with suit, rank, faceUp flag, and custom attrs map

   * Implement Deck with shuffle() and draw()

 * Michael Setji (Domain)
   * Implement Hand (add, remove, getCards) and Pile

   * Implement Player with id, hand, and score fields

 * Ashley Ruan (Rules)
   * Define GameRules interface and GameState record

   * Define GamePhase enum and GameEvent sealed interface

 * Andrew Li (Rules)
   * Implement BlackjackRules: initGame, isValidMove (hit/stand)

   * Implement BlackjackRules: applyMove and checkWinCondition

 * Michael Lei (UI)
   * Set up JavaFX project structure and main application scaffold

   * Implement basic card rendering component (face-up and face-down)

 * Lydia Jung (UI)
   * Implement game table layout — player hand zone and deck/discard piles

   * Wire hit/stand buttons to GameSession.submitMove()

 * Allen Yao (Lobby)
   * Implement lobby/game selection screen with game list

   * Implement navigation between lobby and game table scenes

 * Carrie Hang (Persistence)
   * Define GameConfig JSON schema for storing game parameters

   * Implement config loader — parse JSON into GameRules-compatible config object


### Sprint 2

 * Extend rules engine with Go Fish fully playable end-to-end

 * Wire GameSession event system to JavaFX UI — UI reacts to CardDealt, TurnChanged, GameOver events

 * Add card flip and deal animations to UI

 * Authoring tool: build game template picker screen and Blackjack parameter form (sliders, toggles)

 * Config save/load: user variants written to and read from JSON on disk

 * Update lobby to show both built-in games and user-saved variants


### Sprint 3

 * Authoring tool: card & deck designer — custom suit names, rank names, and point values

 * Add live preview panel in authoring tool showing table layout as user edits settings

 * Validate all user-authored variants on save with error messages for invalid configs

 * Full lobby flow: browse, preview, and launch any built-in or custom game

 * UI polish: consistent styling, responsive layouts, keyboard navigation

 * Integration testing across all subsystems — fix cross-team interface gaps


### Sprint 4 (Complete)

 * Stretch: win condition rule builder (simple DSL — target score, card count limits, round-end triggers)

 * Stretch: third built-in game variant

 * End-to-end testing of all user flows from lobby through authoring to gameplay

 * Performance: smooth animations, no UI freezes during rule evaluation

 * Documentation: README, architecture diagram, authoring guide for end users

 * Final demo preparation — two teams cross-play each other's authored games
