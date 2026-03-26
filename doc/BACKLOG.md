Initial Backlog (doc/BACKLOG.md)

Write at least six Use Cases per team member (including your LLM Teammate) that describe key features of your project (for instance, answering the question "How does the user load a game?"). These will serve as the project's initial Backlog. Focus on features you plan to demo during the first two Sprints (i.e., the project's highest priority features). Note, they can be similar to those given in the assignment specification or previous project Functional Requirements, but should include more detail specific to your project's goals that you might be able to implement with a few small GIT commits.

Note: these will be used later as tests for your API design and then added to your project as Gitlab Issues at the start of each Sprint.

#### Carrie Hang — Game Setup & Initialization
* *UC-01: Load Blackjack Game* 
The user launches the application and selects "Blackjack" from the main menu. The system instantiates a BlackjackRules object, passes it to GameManager, and calls GameManager.startGame(). A fresh GameState is created with phase BETTING, a standard 52-card Deck is built and shuffled, and the JavaFX scene transitions to the Blackjack table view.
* *UC-02: Configure Player Count* 
Before starting, the user selects 1–4 human players from a lobby screen. The system creates a Player object for each, assigns them to GameState.players, and positions their hand zones on the table layout. A dealer Player is always added automatically with a DealerStrategy.
* *UC-03: Set Starting Balance* 
Each player is prompted to enter or confirm a starting chip balance (default: 1000). The system stores the balance in Player.attributes["balance"] and renders it in the HUD label above each player's hand zone. Input is validated to reject non-positive values.
* *UC-04: Shuffle and Cut the Deck* 
After setup, BlackjackRules.setupDeck() builds a configurable number of standard 52-card decks (default: 6), shuffles them, and places a cut card at a random position in the bottom quarter. The deck is stored in GameState.zones[DRAW]. A shuffle animation plays in the UI.
* *UC-05: Deal Initial Cards* 
The user clicks "Deal." BlackjackRules.dealCards() distributes two cards to each player and two to the dealer — one dealer card face-down. Cards animate from the deck zone to each hand zone. GameState.phase advances to PLAYER_TURN.
* *UC-06: Reset and Replay* 
After a round ends, the user clicks "New Round." The system calls GameManager.resetRound(), clears all hand zones back to the draw pile, resets GameState.phase to BETTING, and re-enables the bet input controls without rebuilding the full game object.

#### Andrew Li — Betting System
* *UC-07: Place a Bet* 
During the BETTING phase, each player drags chip tokens or enters a numeric value into their bet box. The system calls BlackjackRules.validateAction(PLACE_BET, player, payload), checks that the bet is ≤ Player.attributes["balance"] and ≥ the table minimum (default: 10), and stores the bet in GameState.bets[playerId].
* *UC-08: Increase or Decrease Bet* 
The player clicks "+" or "−" chip buttons (denominations: 5, 10, 25, 100, 500) to adjust their pending bet. Each click fires a BET_CHANGED event on the EventBus, updating the bet display label in real time without committing the bet until "Deal" is clicked.
* *UC-09: Double Down* 
When it is the player's turn and they have exactly two cards, a "Double Down" button appears. The player clicks it; BlackjackRules.validateAction(DOUBLE_DOWN, player, state) confirms the player's balance covers the extra bet. The bet doubles, one card is dealt, and the turn ends for that hand.
* *UC-10: Place Insurance Bet* 
If the dealer's face-up card is an Ace, an "Insurance?" dialog appears. The player may place a side bet up to half their original bet. The system stores it in GameState.sideBets[playerId]. Insurance pays 2:1 if the dealer has Blackjack, resolved before player turns continue.
* *UC-11: Collect Winnings* 
After the dealer's turn resolves, BlackjackRules.applyAction(RESOLVE_BETS) iterates over all players, compares hand values, and calls GameManager.adjustBalance(player, delta) for each outcome (win, loss, push, blackjack pays 3:2). The HUD balance labels animate to their new values.
* *UC-12: View Bet History* 
The player opens a "History" panel from the HUD. The system reads from StateSerializer.roundHistory and renders a scrollable table showing round number, bet amount, outcome, and net change. The panel is a separate JavaFX Stage and does not interrupt gameplay.

#### Michael Setji — Player Actions (Hit, Stand, Split)
* *UC-13: Hit* 
During PLAYER_TURN, the active player clicks "Hit." BlackjackRules.validateAction(HIT, player, state) checks the hand is not bust and the player has not stood. applyAction draws the top card from GameState.zones[DRAW], adds it to the player's hand, and checks for bust. If bust, the hand is marked BUST and the turn passes.
* *UC-14: Stand* 
The active player clicks "Stand." BlackjackRules.validateAction(STAND, player, state) always returns valid during PLAYER_TURN. applyAction marks the player's hand as STANDING and advances GameState.currentPlayerIndex. If all players have acted, phase transitions to DEALER_TURN.
* *UC-15: Split a Pair* 
If the player's first two cards share the same rank, a "Split" button appears. The player clicks it; the system creates a second hand for that player, moves one card to it, deals one new card to each hand, and charges the original bet amount again. Each hand is then played independently in sequence.
* *UC-16: Play Split Hands in Sequence* 
After splitting, the system highlights the first split hand. The player completes actions on it (hit/stand/double), then the UI automatically activates the second hand. GameState tracks hands as a list per player so the turn-order logic iterates over hands, not just players.
* *UC-17: Surrender* 
If the ruleset enables late surrender, a "Surrender" button appears on the player's first action. Clicking it calls applyAction(SURRENDER), returns half the bet to the player, marks the hand SURRENDERED, and skips to the next player. The surrendered cards animate back toward the discard pile.
* *UC-18: Keyboard Shortcuts for Actions* 
The player can press H to Hit, S to Stand, D to Double Down, and P to Split (when available). The JavaFX scene's setOnKeyPressed handler maps these keys to the same action methods as the button clicks, with the same validation path.

#### Brian Chen — Dealer Logic & Win Conditions
* *UC-19: Reveal Dealer's Hole Card* 
When all players have completed their turns, GameState.phase transitions to DEALER_TURN. The dealer's face-down card flips face-up via a CSS RotateTransition on its CardView node. The dealer's hand value label updates to show the true total.
* *UC-20: Dealer Draws to 17* 
BlackjackRules.applyAction(DEALER_DRAW) runs in a loop: while the dealer's hand value is < 17 (or is a soft 17 depending on ruleset config), the system draws a card from GameState.zones[DRAW] and adds it to the dealer's hand with a 600ms delay between each draw for animation.
* *UC-21: Detect Blackjack* 
Immediately after the initial deal, BlackjackRules.checkWinCondition() checks each player's hand for a natural Blackjack (Ace + 10-value card). If found and the dealer does not also have Blackjack, the player's hand is marked BLACKJACK, a visual banner displays, and the hand pays 3:2 before play continues for other players.
* *UC-22: Resolve Bust* 
After each card dealt (player or dealer), BlackjackRules recalculates hand value using Ace-as-1-or-11 logic. If value > 21, the hand is marked BUST. A bust banner animates over the hand zone. Bust players lose their bet immediately; a bust dealer means all non-bust players win.
* *UC-23: Push (Tie) Resolution* 
After the dealer stands, any player whose hand value equals the dealer's (and neither is bust) is declared a push. applyAction(RESOLVE_BETS) returns the original bet to the player's balance unchanged. The hand zone displays a "Push" badge.
* *UC-24: End-of-Round Summary* 
After all bets are resolved, GameManager emits a ROUND_ENDED event. The EventBus triggers the UI to display a summary overlay showing each player's result (Win/Loss/Push/Blackjack/Bust), net chip change, and updated balance. A "Next Round" button dismisses the overlay and calls UC-06.

#### Ashley Ruan — Card & Deck Rendering (JavaFX UI)
* *UC-25: Render a Card Face-Up* 
When a Card is dealt face-up, the system looks up the card's suit and rank, loads the corresponding image from /resources/cards/ (e.g. ace_of_spades.png), and renders it in an ImageView inside a CardView StackPane. The card displays rank labels at top-left and bottom-right corners.
* *UC-26: Render a Card Face-Down* 
When the dealer's hole card is dealt, the system renders a CardView with the card back image. The Card object exists in GameState but its rank and suit are not exposed to the UI until UC-19 triggers cardView.flip().
* *UC-27: Animate Card Deal* 
When dealCards() adds a card to a hand zone, the CardView starts at the deck zone's screen position and uses a JavaFX TranslateTransition (300ms, ease-out) to slide to the target hand zone position. Cards are dealt sequentially with a 150ms stagger between each.
* *UC-28: Fan Cards in Hand Zone* 
As cards are added to a player's hand, the HandZoneView recalculates layout so cards fan out horizontally with a fixed overlap offset (30px). If a hand exceeds 5 cards, the offset scales down to keep all cards within the zone bounds. Hand value is recalculated and the label updates after each card.
* *UC-29: Highlight Active Player* 
When GameState.currentPlayerIndex changes, the EventBus fires TURN_CHANGED. The UI highlights the active player's hand zone with a colored border (CSS -fx-border-color) and dims all other zones. Action buttons (Hit, Stand, etc.) are only enabled for the active player's zone.
* *UC-30: Responsive Table Layout* 
The main table scene uses a JavaFX AnchorPane with percentage-based anchors so that resizing the window reflows player zones, the dealer zone, and the deck widget without overlap. Minimum window size is enforced at 1024×768.

#### Lydia Jung — Game State Persistence & Navigation
* *UC-31: Save Game Mid-Session* 
The user clicks "Save" from the menu. StateSerializer.serialize(gameState) converts the current GameState, all player balances, hand contents, and round number to a JSON string and writes it to a file at a user-chosen path via FileChooser. A toast notification confirms the save.
* *UC-32: Load a Saved Game* 
The user selects "Load Game" from the main menu. A FileChooser opens, the user picks a .json save file, and StateSerializer.restore(json) reconstructs the GameState, re-instantiates Player objects, and rehydrates all zones. The JavaFX scene transitions directly to the table view at the correct phase.
* *UC-33: Undo Last Action* 
The user presses Ctrl+Z or clicks "Undo." StateSerializer.undoStack.pop() retrieves the previous GameState snapshot, and GameManager replaces the current state. The UI re-renders all zones and balance labels to match. Undo is limited to the current round and disabled during dealer turn.
* *UC-34: Navigate Back to Main Menu* 
The user clicks "Main Menu" from the pause menu. A confirmation dialog appears ("Current round progress will be lost"). On confirm, GameManager.endGame() is called, the current scene is replaced with the main menu scene, and all game objects are dereferenced for GC.
* *UC-35: View Game Rules Reference* 
The user clicks "Rules" from the pause menu or main menu. A modal Stage opens displaying Blackjack rules (hit/stand thresholds, payout ratios, split rules) loaded from a rules.md resource file rendered in a WebView. The modal is dismissible without affecting game state.
* *UC-36: Track Session Statistics* 
After each round, GameManager emits ROUND_ENDED with result data. A StatisticsPlugin implements GamePlugin listens on the EventBus and appends the result to an in-memory list. The user can open a "Stats" panel showing hands played, win rate, and net chip change for the current session.

#### Michael Lei — Abstract Framework & New Game Registration
* *UC-37: Register a New Game Type* 
A developer creates a class MyGameRules implements GameRules, implements the five interface methods, and registers it with GameRegistry.register("MyGame", MyGameRules.class). The main menu dynamically reads GameRegistry.listGames() and adds "MyGame" as a selectable option without any other code changes.
* *UC-38: Define a Custom Deck*
A developer calls DeckBuilder.addCard(suit, rank, attributes) in their GameRules.setupDeck() implementation to construct a non-standard deck (e.g., UNO's 108-card deck or SET's 81-card deck). The Deck class accepts any List<Card> so no subclassing is required.
* *UC-39: Define Custom Zones* 
In GameRules.setupDeck(), the developer declares named zones via GameState.addZone(name, ZoneType). The UI's ZoneViewFactory reads the zone list and instantiates the appropriate ZoneView (hand, pile, or grid layout) for each, positioning them according to a layout descriptor the rules class provides.
* *UC-40: Validate an Action via Rules Interface* 
When the GameManager receives any Action, it calls rules.validateAction(action, player, state) which returns a ValidationResult (valid flag + optional error message). If invalid, the UI shows the error message in a toast and does not apply the action. This keeps validation logic fully inside the rules class.
* *UC-41: Emit Custom Events from Rules* 
A GameRules implementation can call eventBus.emit(new GameEvent("UNO_CALLED", payload)) inside applyAction. The UIAdapter or any GamePlugin may subscribe to custom event types by string key, allowing game-specific UI effects without coupling to the framework's core event enum.
* *UC-42: Switch Games Without Restart* 
The user finishes a Blackjack session and selects "Switch Game" from the end-of-session screen. The system calls GameManager.loadRules(GameRegistry.get("UNO")), re-runs setupDeck() and dealCards(), and transitions to the UNO table scene — all without restarting the JVM or re-showing the main menu.

#### Allen Yao — Multiplayer & Player Management
* *UC-43: Add a Human Player* 
From the lobby screen, a user clicks "Add Player" and enters a display name. The system validates the name is non-empty and unique, creates a Player(id, name, HumanStrategy), and adds them to the GameState.players list. The lobby UI updates to show the new player's seat with their name and starting balance.
* *UC-44: Remove a Player Between Rounds* 
Between rounds, a player clicks "Leave Table." GameManager.removePlayer(playerId) is called, the player's seat zone is removed from the layout, and remaining players' zones reflow. The removed player's balance is recorded in StatisticsPlugin as their final chip count.
* *UC-45: Add an AI Player* 
The user clicks "Add Bot" and selects a difficulty (Basic, Optimal). The system creates a Player with BasicDealerStrategy (always hits below 17) or OptimalStrategy (uses a basic strategy table loaded from strategy.json). The AI player's action is computed automatically and executed after a 1-second simulated delay.
* *UC-46: AI Player Takes Turn Automatically* 
When GameState.currentPlayerIndex points to an AI player, GameManager calls player.strategy.chooseAction(state), receives an Action, and immediately calls processAction(action) without waiting for UI input. A "thinking" spinner shows on the AI player's zone during the simulated delay.
* *UC-47: Display All Players' Scores* 
At any point during the game the user can hover over any player's hand zone to see a tooltip showing: current hand value, bet amount, current balance, and win/loss record for the session. This data is read directly from GameState and StatisticsPlugin with no additional network calls.
* *UC-48: Enforce Turn Order* 
GameManager.processAction(action) checks action.playerId == GameState.players[currentPlayerIndex].id before calling validateAction. If a different player attempts to act out of turn, the action is rejected silently and logged to the EventBus as an INVALID_ACTION event. The UI disables action buttons for non-active players to prevent this.

#### LLM Teammate Larry — AI Assistance & Smart Features
* *UC-49: Suggest Optimal Move* 
The player clicks "Hint." The LLM teammate's HintPlugin calls the Anthropic API with the player's hand value, the dealer's up-card, and the current bet. The API returns the basic-strategy recommendation (Hit/Stand/Double/Split). The suggestion appears as a dismissible tooltip above the action buttons within 2 seconds.
* *UC-50: Explain a Rule On Demand* 
The player right-clicks any action button (Hit, Split, Insurance, etc.) and selects "Explain this." The system sends a prompt to the LLM: "Explain the Blackjack rule for [action] in 2 sentences." The response renders in a small popover anchored to the button. No game state is modified.
* *UC-51: Generate a Custom Rule Variant* 
From the settings screen, the user describes a house rule in plain text (e.g., "Dealer hits on soft 17"). The LLM parses the description and returns a JSON patch for the BlackjackRules config object (e.g., {"dealerHitsSoft17": true}). The system validates and applies the patch to the active GameRules instance.
* *UC-52: Summarize Session Performance* 
At the end of a session, the user clicks "Recap." The system sends the session's roundHistory list (serialized as JSON) to the LLM and requests a plain-English summary of performance trends ("You won 60% of hands but lost on double-downs — consider your doubling thresholds"). The summary renders in the Stats panel.
* *UC-53: Generate a New Card Game Specification* 
A developer opens the "Game Generator" dev tool and describes a game in natural language ("a two-player fishing game where you match ranks"). The LLM returns a skeleton GameRules Java class with method stubs, Javadoc comments, and placeholder logic. The developer copies it into the project as a starting point.
* *UC-54: Detect Unusual Play Patterns* 
After every round, LLMAnalysisPlugin sends the last 10 actions to the LLM with the prompt: "Flag any statistically unusual decisions and explain why." If the model flags something (e.g., standing on 12 against a dealer 3), it posts a non-intrusive notification to the HUD. The feature can be toggled off in settings.

