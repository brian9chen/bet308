package oogasalad.usecases;

// ============================================================
// USE CASE FILE: Game Setup & Initialization (Carrie Hang)
// Covers: UC-01 (Load Blackjack), UC-02 (Configure Player Count),
//         UC-03 (Set Starting Balance), UC-04 (Shuffle & Cut),
//         UC-05 (Deal Initial Cards), UC-06 (Reset and Replay)
//
// APIs used:
//   - oogasalad.api.engine  (GameEngine, GameSession, GameSessionSetup, PlayerSeat, EngineConfig)
//   - oogasalad.api.rules   (GameRules, RulesSetupContext, RulesConfig)
//   - oogasalad.api.model   (GameState, GamePhase, CardInstance, ZoneState)
//   - oogasalad.api.plugin  (GameRegistry, EventBus, GameEvent)
//   - oogasalad.api.ui      (TableUiAdapter)
// ============================================================

import oogasalad.api.engine.*;
import oogasalad.api.model.*;
import oogasalad.api.plugin.*;
import oogasalad.api.rules.*;
import oogasalad.api.ui.rendering.*;

import java.util.*;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * GameSetupUseCase demonstrates the full lifecycle from application launch to
 * the first player turn, and the reset-round flow at the end.
 *
 * In the real project this logic is split: the main menu controller handles
 * UC-01/02/03, an engine bootstrap class handles UC-04/05, and a "New Round"
 * button handler handles UC-06.  This single class stitches them together
 * procedurally so the collaboration between APIs is easy to follow.
 */
public class UC_GameSetup_CarrieHang {

    private static final Logger LOG = LogManager.getLogger(UC_GameSetup_CarrieHang.class);

    // ---------------------------------------------------------------
    // Mocked implementations (stand-ins until real classes are built)
    // ---------------------------------------------------------------

    /** UC-01 helper – minimal EngineConfig for a Blackjack session. */
    static class BlackjackEngineConfig implements EngineConfig {
        @Override public int maxHumanPlayers() { return 4; }
        // Fixed seed for deterministic test; swap for SecureRandom in production.
        @Override public RandomSource randomSource() {
            return new RandomSource() {
                final Random rng = new Random(42);
                @Override public int nextInt(int bound) { return rng.nextInt(bound); }
                @Override public double nextDouble() { return rng.nextDouble(); }
            };
        }
    }

    /** UC-02 helper – one human seat built from lobby input. */
    static PlayerSeat makeSeat(String playerId, String displayName, int startingBalance) {
        return new PlayerSeat() {
            @Override public String playerId()       { return playerId; }
            @Override public String displayName()    { return displayName; }
            @Override public int startingBalance()   { return startingBalance; }
        };
    }

    /** UC-02 helper – the dealer spec supplied by the lobby. */
    static DealerSpec makeDealerSpec() {
        return new DealerSpec() {
            @Override public String dealerId()    { return "DEALER"; }
            // "BLACKJACK_DEALER" is a strategyId registered in a DealerStrategyRegistry
            @Override public String strategyId() { return "BLACKJACK_DEALER"; }
        };
    }

    /**
     * Stub GameSessionSetup that packages player seats + dealer + initial phase.
     * In production this is built by the lobby controller from UI form values.
     */
    static GameSessionSetup buildSetup(List<PlayerSeat> seats) {
        return new GameSessionSetup() {
            @Override public List<PlayerSeat>      humanSeats()    { return seats; }
            @Override public Optional<DealerSpec>  dealerSpec()    { return Optional.of(makeDealerSpec()); }
            // Phase starts at BETTING so players place bets before the deal.
            @Override public GamePhase             initialPhase()  { return GamePhase.BETTING; }
        };
    }

    // ---------------------------------------------------------------
    // UC-01 + UC-02 + UC-03 – Launch, configure players, set balances
    // ---------------------------------------------------------------

    /**
     * Simulates the main-menu controller pressing "Play Blackjack" after the
     * lobby screen is filled in.
     *
     * Collaboration chain:
     *   GameRegistry → GameRulesFactory → GameRules
     *   GameEngine.startSession() → GameSession (owns GameState)
     *   TableUiAdapter.bind() → begins listening to EventBus
     */
    public GameSession launchBlackjack(
            GameRegistry registry,
            GameEngine engine,
            TableUiAdapter ui,
            EventBus eventBus,
            String[] playerNames,       // UC-02: 1-4 names from lobby
            int[] startingBalances      // UC-03: one balance per player
    ) throws UnknownGameException {

        // UC-01: Resolve Blackjack rules through the registry (no hard-coded class name).
        Optional<GameRulesFactory> factoryOpt = registry.getFactory("BLACKJACK");
        if (factoryOpt.isEmpty()) throw new UnknownGameException("BLACKJACK not registered");
        GameRules rules = factoryOpt.get().create();

        // UC-02 + UC-03: Build one PlayerSeat per name/balance pair.
        // Validation (non-positive balance) happens here before touching the engine.
        List<PlayerSeat> seats = new ArrayList<>();
        for (int i = 0; i < playerNames.length; i++) {
            if (startingBalances[i] <= 0)
                throw new IllegalArgumentException("Balance must be positive for " + playerNames[i]);
            // UC-03: balance stored as PlayerSeat.startingBalance(); engine writes it into
            // PlayerState.balance() during startSession().
            seats.add(makeSeat("P" + (i + 1), playerNames[i], startingBalances[i]));
        }

        GameSessionSetup setup = buildSetup(seats);
        EngineConfig config    = new BlackjackEngineConfig();

        // UC-01: Engine allocates a fresh GameState, sets phase = BETTING,
        //         calls rules.setupDeck() (UC-04 happens inside there).
        GameSession session = engine.startSession(rules, setup, config, eventBus);

        // UC-01: Bind the JavaFX table adapter so it starts rendering the initial state.
        ui.bind(session, eventBus);
        ui.renderInitialLayout(session.state());

        return session;
    }

    // ---------------------------------------------------------------
    // UC-04 – Shuffle and cut the deck  (called inside GameRules.setupDeck)
    // ---------------------------------------------------------------

    /**
     * This inner class is the real BlackjackRules.setupDeck() implementation.
     * The engine calls it during startSession().
     *
     * Collaboration:
     *   RulesSetupContext.config() → reads "deckCount" from rulesConfig
     *   RulesSetupContext.state()  → populates the DRAW zone with shuffled cards
     */
    static class BlackjackSetupExample {

        void setupDeck(RulesSetupContext ctx) throws RulesSetupException {
            RulesConfig cfg = ctx.config();
            // "deckCount" is a required key in GameSpec.rulesConfig() for Blackjack.
            int deckCount = (int) cfg.parameters().getOrDefault("deckCount", 6);
            if (deckCount < 1 || deckCount > 8)
                throw new RulesSetupException("deckCount must be 1–8, got " + deckCount);

            GameState state = ctx.state();
            ZoneState drawPile = state.findZone("DRAW")
                    .orElseThrow(() -> new RulesSetupException("DRAW zone not found"));

            // UC-04: Build deckCount × 52 cards and shuffle using the engine's RandomSource.
            // (RandomSource is injected into BlackjackRules at construction time.)
            List<CardInstance> deck = buildStandardCards(deckCount);
            Collections.shuffle(deck); // real impl uses RandomSource.nextInt for determinism

            // UC-04: Place cut card in the bottom quarter.
            // Implementation inserts a sentinel CardInstance with attribute "cutCard"=true.
            int cutPosition = deck.size() - deck.size() / 4;
            deck.add(cutPosition, makeCutCard());

            // All cards go into the DRAW zone; engine/UI sees them there.
            drawPile.cards().addAll(deck);

            // UI will show a shuffle animation triggered by "DECK_SHUFFLED" event (UC-04).
            // (EventBus is available via RulesExecutionContext, not setup context, so
            //  a DECK_READY event is emitted later by the engine after setup completes.)
        }

        private List<CardInstance> buildStandardCards(int deckCount) {
            // Abbreviated: full impl iterates suits × ranks × deckCount.
            return new ArrayList<>();
        }

        private CardInstance makeCutCard() {
            return new CardInstance() {
                @Override public String instanceId()              { return "CUT_CARD"; }
                @Override public String cardId()                  { return "CUT"; }
                @Override public boolean faceUp()                 { return false; }
                @Override public Map<String, Object> attributes() {
                    return Map.of("cutCard", true);
                }
            };
        }
    }

    // ---------------------------------------------------------------
    // UC-05 – Deal initial cards
    // ---------------------------------------------------------------

    /**
     * Simulates the "Deal" button handler.
     *
     * Collaboration:
     *   PlayerSessionController.handle(DEAL intent)
     *   → GameEngineGateway.submit(GameAction DEAL)
     *   → GameSession.processAction()
     *   → GameRules.validateAction() then applyAction()
     *   → EventBus publishes "CARD_DEALT" × N for animations
     *   → TableUiAdapter.onPhaseChanged(PLAYER_TURN)
     */
    public void dealInitialCards(GameSession session, EventBus eventBus) {
        // The engine's processAction() routes a DEAL action to BlackjackRules.applyAction(),
        // which draws 2 cards per player + 2 for dealer (1 face-down).
        // After all deals, it advances phase to PLAYER_TURN.
        GameAction dealAction = makeAction("DEALER", ActionType.DEAL, emptyPayload());
        ActionProcessingResult result = session.processAction(dealAction);

        if (!result.accepted()) {
            // Shouldn't happen if phase == BETTING, but surface to UI if it does.
            result.errorMessage().ifPresent(msg -> LOG.warn("Deal rejected: {}", msg));
        }
        // UC-05: Each card dealt emits a "CARD_DEALT" event; TableUiAdapter animates them.
        // Phase change to PLAYER_TURN is also published; UI enables action buttons.
    }

    // ---------------------------------------------------------------
    // UC-06 – Reset and replay
    // ---------------------------------------------------------------

    /**
     * "New Round" button handler.
     *
     * Collaboration:
     *   GameSession.resetRound()
     *   → clears hand zones, moves cards back to DRAW
     *   → resets phase to BETTING
     *   → emits "ROUND_RESET" event
     *   → TableUiAdapter.refreshFromModel() redraws clean table
     *   → TableUiAdapter.onPhaseChanged(BETTING) re-enables bet inputs
     */
    public void resetRound(GameSession session, TableUiAdapter ui) {
        // UC-06: resetRound() keeps the session alive (players/balances intact)
        //         but wipes cards and resets the phase.
        session.resetRound();

        // The engine publishes events; UI reacts via EventBus listeners.
        // This explicit call is a fallback if the UI missed the event.
        ui.refreshFromModel(session.state());
        ui.onPhaseChanged(GamePhase.BETTING);
    }

    // ---------------------------------------------------------------
    // Small helpers used above
    // ---------------------------------------------------------------

    private GameAction makeAction(String playerId, ActionType type, ActionPayload payload) {
        return new GameAction() {
            @Override public String playerId()        { return playerId; }
            @Override public ActionType type()        { return type; }
            @Override public ActionPayload payload()  { return payload; }
        };
    }

    private ActionPayload emptyPayload() {
        return new ActionPayload() {
            @Override public Optional<Integer> betAmount()       { return Optional.empty(); }
            @Override public Optional<Integer> sideBetAmount()   { return Optional.empty(); }
            @Override public Optional<String>  targetHandId()    { return Optional.empty(); }
            @Override public Map<String, Object> rawAttributes() { return Map.of(); }
        };
    }
}
