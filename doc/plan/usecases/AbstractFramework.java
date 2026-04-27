package oogasalad.usecases;

// ============================================================
// USE CASE FILE: Abstract Framework & New Game Registration (Michael Lei)
// Covers: UC-37 (Register a New Game Type), UC-38 (Define a Custom Deck),
//         UC-39 (Define Custom Zones), UC-40 (Validate Action via Rules Interface),
//         UC-41 (Emit Custom Events from Rules), UC-42 (Switch Games Without Restart)
//
// APIs used:
//   - oogasalad.api.plugin        (GameRegistry, GameRulesFactory, EventBus, GameEvent)
//   - oogasalad.api.rules         (GameRules, RulesSetupContext, RulesConfig,
//                                   ValidationResult, RulesExecutionContext,
//                                   RulesSetupException, RulesValidationException,
//                                   RulesExecutionException)
//   - oogasalad.api.model         (GameState, GameAction, ActionType, ActionPayload,
//                                   ZoneState, ZoneType, CardInstance, GamePhase)
//   - oogasalad.api.authoring     (GameSpec, DeckDef, CardEntry, CardPrototype,
//                                   CardSchema, AttributeDerivation, ZoneDef,
//                                   GameSpecCompiler, CompiledGame, InvalidGameSpecException)
//   - oogasalad.api.engine        (GameEngine, GameSession, GameSessionSetup, EngineConfig)
// ============================================================

import oogasalad.api.authoring.*;
import oogasalad.api.engine.*;
import oogasalad.api.model.*;
import oogasalad.api.plugin.*;
import oogasalad.api.rules.*;

import java.util.*;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * AbstractFrameworkUseCase demonstrates extensibility:
 * how a developer adds a brand-new game to the framework
 * and how the engine/rules/event system remain game-agnostic.
 */
public class UC_AbstractFramework_MichaelLei {

    private static final Logger LOG = LogManager.getLogger(UC_AbstractFramework_MichaelLei.class);

    // ================================================================
    // UC-37 – Register a New Game Type
    // ================================================================

    /**
     * A developer implements GameRules for a new game, then registers it.
     *
     * Collaboration:
     *   MyGameRules (developer class)   → implements GameRules
     *   GameRegistry.register()         → maps "MY_GAME" → factory
     *   Main menu controller             → calls GameRegistry.listGameIds()
     *                                     and shows a button per id (no if/else needed)
     *
     * UC-37: No engine code changes are required. The main menu dynamically reads
     * the registry, so "MY_GAME" appears as an option automatically.
     */
    public void registerMyGame(GameRegistry registry) {
        // Developer writes this one line; the engine and UI pick it up automatically.
        registry.register("MY_GAME", MyGameRules::new);

        // Verify the registry knows about it (simulates main-menu list call).
        List<String> ids = registry.listGameIds();
        assert ids.contains("MY_GAME") : "Registration failed";
        LOG.info("[REGISTRY] Available games: {}", ids);
    }

    /**
     * Minimal custom GameRules implementation used by UC-37–UC-42.
     * Demonstrates required interface methods and two extension points:
     * custom deck (UC-38), custom zones (UC-39), custom events (UC-41).
     */
    static class MyGameRules implements GameRules {

        @Override
        public String gameId() { return "MY_GAME"; }

        // -------------------------------------------------------
        // UC-38 + UC-39 – Custom Deck and Custom Zones
        // -------------------------------------------------------

        /**
         * UC-38: Build a non-standard deck using the authoring DeckDef model.
         *        Here we construct a simple 40-card deck (4 suits × 10 ranks).
         *
         * UC-39: Declare named zones; ZoneViewFactory will create matching views.
         *
         * Collaboration:
         *   RulesSetupContext.config()        → reads "deckType" from rulesConfig
         *   RulesSetupContext.state()         → adds zones + cards to GameState
         *   CardInstance attributes           → arbitrary map (no forced rank/suit keys)
         */
        @Override
        public void setupDeck(RulesSetupContext ctx) throws RulesSetupException {
            RulesConfig cfg = ctx.config();
            GameState state = ctx.state();

            // UC-39: Zones are declared by name; the UI's ZoneViewFactory reads them.
            // (In the real engine, addZone would be a method on a mutable state builder;
            //  shown conceptually here.)
            String[] zoneNames = {"DRAW", "DISCARD", "P1_HAND", "P2_HAND"};
            ZoneType[] zoneTypes = {ZoneType.DRAW_PILE, ZoneType.DISCARD_PILE, ZoneType.HAND, ZoneType.HAND};

            for (int i = 0; i < zoneNames.length; i++) {
                final String name = zoneNames[i];
                final ZoneType type = zoneTypes[i];
                // state.addZone(name, type); // engine's mutable builder API
                LOG.info("[ZONE] added zone: {} type={}", name, type);
            }

            // UC-38: Build cards using attribute maps (deck-agnostic).
            // "suit" and "rank" are MY_GAME-specific attribute names; the engine doesn't care.
            String[] suits = {"A", "B", "C", "D"};
            int[] ranks    = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10};
            List<CardInstance> deck = new ArrayList<>();

            for (String suit : suits) {
                for (int rank : ranks) {
                    final String s = suit;
                    final int r = rank;
                    deck.add(new CardInstance() {
                        @Override public String instanceId() { return s + r + "_" + UUID.randomUUID(); }
                        @Override public String cardId()     { return s + r; }
                        @Override public boolean faceUp()    { return true; }
                        @Override public Map<String, Object> attributes() {
                            return Map.of("suit", s, "rank", r, "myGameValue", r);
                        }
                    });
                }
            }

            // UC-38: Shuffle and put in DRAW zone.
            Collections.shuffle(deck);
            ZoneState drawZone = state.findZone("DRAW")
                    .orElseThrow(() -> new RulesSetupException("DRAW zone not initialized"));
            drawZone.cards().addAll(deck);
        }

        // -------------------------------------------------------
        // UC-40 – Validate an action via the Rules interface
        // -------------------------------------------------------

        /**
         * UC-40: Engine calls validateAction before applyAction for EVERY action.
         *
         * Collaboration:
         *   GameAction.type()         → route to the correct validator
         *   GameState                 → read current phase, player hand, etc.
         *   ValidationResult          → valid flag + optional user-facing message
         *
         * UI behavior (UC-40): If valid() == false, the engine returns the error
         * message to the caller (GameSession.processAction returns ActionProcessingResult
         * with errorMessage), and the UI shows it as a toast without applying the action.
         */
        @Override
        public ValidationResult validateAction(GameAction action, String playerId, GameState state)
                throws RulesValidationException {

            // Example: only allow DEAL during BETTING phase.
            if (action.type() == ActionType.DEAL && state.phase() != GamePhase.BETTING) {
                return invalid("Cannot deal outside of the betting phase.");
            }

            // More complex rules would check hand state, balance, etc.
            return valid();
        }

        // -------------------------------------------------------
        // UC-41 – Emit custom events from rules
        // -------------------------------------------------------

        /**
         * UC-41: Rules can publish arbitrary string-keyed events.
         * The UI or plugins subscribe by that key; no framework enum change needed.
         *
         * Collaboration:
         *   RulesExecutionContext.eventBus() → publish custom event
         *   EventBus.subscribe("MY_GAME_SPECIAL") → any listener (UI/plugin) picks it up
         */
        @Override
        public void applyAction(GameAction action, String playerId, GameState state)
                throws RulesExecutionException {

            // ... apply game-specific state changes via cardOps / balanceOps ...

            // UC-41: Emit a custom event that is meaningless to the core framework
            // but meaningful to a UI plugin or stats tracker for MY_GAME.
            // (eventBus is available through RulesExecutionContext at call sites;
            //  stored here as a field injected at construction time in the real impl.)
            LOG.info("[RULES] MY_GAME_SPECIAL event would be published here via eventBus");
        }

        @Override
        public void resolveRound(GameState state) throws RulesExecutionException {
            // Game-specific win condition resolution.
            LOG.info("[RULES] MY_GAME round resolved");
        }
    }

    // ================================================================
    // UC-38 – Define a Custom Deck via the Authoring API (GameSpec path)
    // ================================================================

    /**
     * Shows how the AUTHORING environment (not just GameRules.setupDeck) specifies
     * a custom deck using the DeckDef / CardPrototype / CardSchema model.
     *
     * Collaboration:
     *   CardSchema        → defines attribute names + derivations for this deck type
     *   CardPrototype     → one logical card design (main attribute values)
     *   DeckDef           → recipe: prototype × count
     *   GameSpec          → bundles deck + zones + rulesConfig into one serializable unit
     *   GameSpecCompiler  → materializes card instances (main ∪ derived attributes)
     */
    public GameSpec buildCustomDeckSpec() {
        // UC-38: Schema defines "suit" and "rank" as main attributes for MY_GAME.
        // "color" is a derived attribute (suit → color) so authors don't repeat it per card.
        CardSchema schema = new CardSchema() {
            @Override public String id() { return "MY_GAME_CARD"; }
            @Override public List<String> mainAttributeNames() { return List.of("suit", "rank"); }
            @Override public List<AttributeDerivation> derivations() {
                // Derive "color" from "suit".
                return List.of(new AttributeDerivation() {
                    @Override public String sourceMainAttribute() { return "suit"; }
                    @Override public String derivedAttribute()    { return "color"; }
                    @Override public Map<String, Object> mainValueToDerivedValue() {
                        return Map.of("A", "red", "B", "red", "C", "black", "D", "black");
                    }
                });
            }
        };

        // UC-38: One CardPrototype per unique design.  Count handles copies.
        List<CardEntry> entries = new ArrayList<>();
        String[] suits = {"A", "B", "C", "D"};
        for (String suit : suits) {
            for (int rank = 1; rank <= 10; rank++) {
                final String s = suit;
                final int r    = rank;
                CardPrototype proto = new CardPrototype() {
                    @Override public CardSchema schema()                      { return schema; }
                    @Override public Map<String, Object> mainAttributeValues() {
                        return Map.of("suit", s, "rank", r);
                    }
                };
                entries.add(new CardEntry() {
                    @Override public CardPrototype prototype() { return proto; }
                    @Override public int count()               { return 1; }
                });
            }
        }

        DeckDef deck = new DeckDef() {
            @Override public String displayName()     { return "My Game Deck"; }
            @Override public List<CardEntry> entries() { return entries; }
        };

        // UC-39: Zone definitions as part of the GameSpec.
        List<ZoneDef> zones = List.of(
                zoneDef("DRAW",    "PILE"),
                zoneDef("DISCARD", "PILE"),
                zoneDef("P1_HAND", "HAND"),
                zoneDef("P2_HAND", "HAND")
        );

        return new GameSpec() {
            @Override public String gameId()                  { return "MY_GAME"; }
            @Override public String displayName()             { return "My Custom Game"; }
            @Override public String archetypeId()             { return "MY_GAME"; }
            @Override public Map<String, Object> rulesConfig(){ return Map.of("deckType", "MY_GAME_CARD"); }
            @Override public DeckDef deck()                   { return deck; }
            @Override public List<ZoneDef> zones()            { return zones; }
        };
    }

    // ================================================================
    // UC-42 – Switch games without restarting the JVM
    // ================================================================

    /**
     * Called from the "Switch Game" button on the end-of-session screen.
     *
     * Collaboration chain:
     *   GameRegistry.getFactory("UNO")    → get new rules factory
     *   GameRulesFactory.create()         → new rules instance
     *   GameEngine.startSession()         → creates a fresh GameSession
     *                                       (reuses the same engine instance)
     *   TableUiAdapter.bind()             → rebind to new session + EventBus
     *   TableUiAdapter.renderInitialLayout() → render UNO-specific zones
     *
     * UC-42: The existing session goes out of scope; GC reclaims it.
     *         No JVM restart; the main window stays open.
     */
    public GameSession switchToUno(
            GameRegistry registry,
            GameEngine engine,
            GameSessionSetup setup,
            EngineConfig config,
            EventBus eventBus
    ) throws UnknownGameException {

        // UC-42: Resolve UNO rules through the registry.
        GameRulesFactory factory = registry.getFactory("UNO")
                .orElseThrow(() -> new UnknownGameException("UNO not registered"));
        GameRules unoRules = factory.create();

        // UC-42: Start a completely new session with UNO rules.
        // The engine is stateless between sessions; only GameSession holds state.
        GameSession newSession = engine.startSession(unoRules, setup, config, eventBus);

        LOG.info("[SWITCH] Switched to UNO. Session phase: {}", newSession.phase());
        return newSession;
        // Caller (JavaFX controller) calls ui.bind(newSession, eventBus) and
        // ui.renderInitialLayout(newSession.state()) to update the scene.
    }

    // ================================================================
    // UC-40 – Validation result helpers (used by MyGameRules)
    // ================================================================

    private static ValidationResult valid() {
        return new ValidationResult() {
            @Override public boolean valid()              { return true; }
            @Override public Optional<String> message()  { return Optional.empty(); }
        };
    }

    private static ValidationResult invalid(String msg) {
        return new ValidationResult() {
            @Override public boolean valid()              { return false; }
            @Override public Optional<String> message()  { return Optional.of(msg); }
        };
    }

    // ================================================================
    // Helper builders
    // ================================================================

    private static ZoneDef zoneDef(String name, String type) {
        return new ZoneDef() {
            @Override public String name() { return name; }
            @Override public String type() { return type; }
        };
    }
}
