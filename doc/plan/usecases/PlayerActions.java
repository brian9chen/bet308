package oogasalad.usecases;

// ============================================================
// USE CASE FILE: Player Actions – Hit, Stand, Split (Michael Setji)
// Covers: UC-13 (Hit), UC-14 (Stand), UC-15 (Split a Pair),
//         UC-16 (Play Split Hands in Sequence),
//         UC-17 (Surrender), UC-18 (Keyboard Shortcuts)
//
// APIs used:
//   - oogasalad.api.player  (PlayerSessionController, Intent, BetDraftController,
//                             GameEngineGateway, ActionAcknowledgement, PlayerInputException)
//   - oogasalad.api.model   (GameAction, ActionType, ActionPayload, GameState,
//                             PlayerState, HandState, HandStatus)
//   - oogasalad.api.engine  (GameSession, ActionProcessingResult)
//   - oogasalad.api.rules   (GameRules, RulesExecutionContext, CardOperations)
//   - oogasalad.api.plugin  (EventBus, GameEvent)
// ============================================================

import oogasalad.api.engine.*;
import oogasalad.api.model.*;
import oogasalad.api.player.*;
import oogasalad.api.plugin.*;
import oogasalad.api.rules.*;

import java.util.*;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * PlayerActionsUseCase shows how button clicks (and keyboard shortcuts) translate
 * into engine actions for the core Blackjack moves.
 *
 * The outer class plays the role of a "PlayerSessionController" implementation.
 * Each public method corresponds to one use case and shows which APIs collaborate.
 */
public class UC_PlayerActions_MichaelSetji implements PlayerSessionController {

    private static final Logger LOG = LogManager.getLogger(UC_PlayerActions_MichaelSetji.class);

    // Injected at construction time by the JavaFX controller.
    private String playerId;
    private BetDraftController betDraft;
    private GameEngineGateway gateway;

    // ---------------------------------------------------------------
    // PlayerSessionController lifecycle (UC-18 hook)
    // ---------------------------------------------------------------

    @Override
    public void initialize(String playerId, BetDraftController betDraft, GameEngineGateway gateway) {
        this.playerId = playerId;
        this.betDraft = betDraft;
        this.gateway  = gateway;
    }

    /**
     * UC-18: Single dispatch point for BOTH button clicks and keyboard shortcuts.
     *
     * The JavaFX scene's setOnKeyPressed maps:
     *   H → Intent("HIT")
     *   S → Intent("STAND")
     *   D → Intent("DOUBLE_DOWN")
     *   P → Intent("SPLIT")
     *
     * Buttons construct the same Intent objects.  This controller routes them here,
     * so validation and engine submission are never duplicated between input paths.
     */
    @Override
    public ActionAcknowledgement handle(Intent intent) throws PlayerInputException {
        return switch (intent.kind()) {
            case "HIT"          -> hit(intent);
            case "STAND"        -> stand(intent);
            case "SPLIT"        -> split(intent);
            case "SURRENDER"    -> surrender(intent);
            case "DOUBLE_DOWN"  -> doubleDown(intent);
            default             -> throw new PlayerInputException("Unknown intent: " + intent.kind());
        };
    }

    // ---------------------------------------------------------------
    // UC-13 – Hit
    // ---------------------------------------------------------------

    /**
     * "Hit" button or H key.
     *
     * Collaboration chain:
     *   Intent("HIT") → buildAction(HIT)
     *   GameEngineGateway.submit()
     *   → GameSession.processAction()
     *   → engine checks turn ownership (only active player may act)
     *   → GameRules.validateAction(HIT):
     *        rejects if HandStatus ≠ ACTIVE
     *   → GameRules.applyAction(HIT):
     *        CardOperations draws top card from DRAW zone → adds to hand
     *        recalculates handValue; if > 21 → sets HandStatus.BUST, advances turn
     *   → EventBus: "CARD_DEALT" (animation), optionally "BUST" (banner)
     */
    private ActionAcknowledgement hit(Intent intent) {
        GameAction action = buildAction(ActionType.HIT, intent);
        return gateway.submit(action);
    }

    // ---------------------------------------------------------------
    // UC-14 – Stand
    // ---------------------------------------------------------------

    /**
     * "Stand" button or S key.
     *
     * Collaboration chain:
     *   GameRules.validateAction(STAND): always valid during PLAYER_TURN for ACTIVE hand
     *   GameRules.applyAction(STAND):
     *        sets HandStatus.STANDING
     *        advances activeHandId / activePlayerId
     *        if all players have acted → transitions phase to DEALER_TURN
     *   EventBus: "TURN_CHANGED" → UI highlights next player; "PHASE_CHANGED" if DEALER_TURN
     */
    private ActionAcknowledgement stand(Intent intent) {
        GameAction action = buildAction(ActionType.STAND, intent);
        return gateway.submit(action);
    }

    // ---------------------------------------------------------------
    // UC-15 – Split a pair
    // ---------------------------------------------------------------

    /**
     * "Split" button or P key.
     *
     * Pre-conditions (enforced by GameRules.validateAction):
     *   - Hand has exactly 2 cards
     *   - Both cards share the same "rank" attribute (or pair attribute configured in rulesConfig)
     *   - Player balance >= original bet (to charge the split bet)
     *
     * Collaboration chain:
     *   GameRules.validateAction(SPLIT): pair check + balance check
     *   GameRules.applyAction(SPLIT):
     *        1. Creates new HandState for the player (via CardOperations / state mutation)
     *        2. Moves one card from original hand to new hand
     *        3. Draws one card into each hand (CardOperations.drawTo)
     *        4. Charges original bet amount to the new hand (BalanceOperations)
     *        5. Sets activeHandId to the first split hand
     *   EventBus: "HAND_SPLIT", "CARD_DEALT" × 2 for animation
     *
     * UC-16 is handled automatically: after applyAction the engine's turn loop
     * iterates over GameState.activePlayer().hands() in order, so split hands
     * are played sequentially without extra code here.
     */
    private ActionAcknowledgement split(Intent intent) {
        // The targetHandId in the payload identifies which hand to split.
        // In a simple case (first hand, index 0) the UI passes the active hand's id.
        String activeHandId = intent.amount().map(Object::toString).orElse("");
        ActionPayload payload = buildPayload(Optional.empty(), Optional.empty(),
                Optional.of(activeHandId));
        GameAction action = new GameAction() {
            @Override public String playerId()       { return playerId; }
            @Override public ActionType type()       { return ActionType.SPLIT; }
            @Override public ActionPayload payload() { return payload; }
        };
        return gateway.submit(action);
    }

    // ---------------------------------------------------------------
    // UC-16 – Play split hands in sequence (engine-side logic shown here)
    // ---------------------------------------------------------------

    /**
     * This static method shows the engine/rules-side logic that makes UC-16 work.
     * It is NOT called by the player controller; it runs inside GameRules.applyAction
     * after a STAND or bust on a split hand.
     *
     * Collaboration:
     *   GameState.activeHandId()       → current hand pointer
     *   PlayerState.hands()            → ordered list (split produces index 1, 2, …)
     *   GameState.activePlayerId()     → advance to next player when all hands done
     *   EventBus "TURN_CHANGED"        → UI highlights the new active hand zone
     */
    public static void advanceSplitHandTurn(GameState state, EventBus bus) {
        String activePlayerId = state.activePlayerId().orElseThrow();
        PlayerState activePlayer = state.findPlayer(activePlayerId).orElseThrow();
        String currentHandId = state.activeHandId().orElseThrow();

        // Find the index of the current hand.
        List<HandState> hands = activePlayer.hands();
        int currentIndex = -1;
        for (int i = 0; i < hands.size(); i++) {
            if (hands.get(i).handId().equals(currentHandId)) {
                currentIndex = i;
                break;
            }
        }

        if (currentIndex < hands.size() - 1) {
            // UC-16: More split hands remain for this player – activate next hand.
            HandState nextHand = hands.get(currentIndex + 1);
            // Engine internal: state.setActiveHandId(nextHand.handId())
            bus.publish(turnChangedEvent(activePlayerId, nextHand.handId()));
        } else {
            // UC-16: All hands for this player done – advance to next player.
            // Engine internal: advance activePlayerIndex, reset activeHandId to hand[0]
            bus.publish(turnChangedEvent(/* nextPlayerId */ "P2", /* nextHandId */ "P2_H0"));
        }
    }

    // ---------------------------------------------------------------
    // UC-17 – Surrender
    // ---------------------------------------------------------------

    /**
     * "Surrender" button (only shown on the player's first action when rule is enabled).
     *
     * Collaboration chain:
     *   GameRules.validateAction(SURRENDER):
     *        checks rulesConfig("lateSurrenderEnabled") == true
     *        checks hand has exactly 2 cards (first action only)
     *   GameRules.applyAction(SURRENDER):
     *        BalanceOperations.adjustBalance(playerId, +bet/2)  → return half bet
     *        sets HandStatus.SURRENDERED
     *        EventBus: "SURRENDER" → UI animates cards toward discard pile
     *        advances turn (same logic as STAND)
     */
    private ActionAcknowledgement surrender(Intent intent) {
        GameAction action = buildAction(ActionType.SURRENDER, intent);
        return gateway.submit(action);
    }

    // ---------------------------------------------------------------
    // UC-18 – Keyboard shortcut dispatcher (wired in JavaFX scene)
    // ---------------------------------------------------------------

    /**
     * Example of how the JavaFX scene sets up keyboard handling.
     *
     * This method would live in the JavaFX controller class; it shows the
     * mapping from KeyEvent to Intent that feeds into handle() above.
     *
     * All keys call handle(), which calls gateway.submit(), which calls
     * GameSession.processAction() – identical path to button clicks.
     */
    public void wireKeyboardShortcuts(javafx.scene.Scene scene) {
        scene.setOnKeyPressed(event -> {
            String intentKind = switch (event.getCode()) {
                case H -> "HIT";
                case S -> "STAND";
                case D -> "DOUBLE_DOWN";
                case P -> "SPLIT";
                default -> null;
            };
            if (intentKind == null) return;
            String finalKind = intentKind;
            Intent intent = new Intent() {
                @Override public String kind()                { return finalKind; }
                @Override public Optional<Integer> amount()  { return Optional.empty(); }
            };
            try {
                ActionAcknowledgement ack = handle(intent);
                if (!ack.accepted())
                    ack.errorMessage().ifPresent(msg -> showToast(msg));
            } catch (PlayerInputException e) {
                showToast(e.getMessage());
            }
        });
    }

    // ---------------------------------------------------------------
    // Private helpers
    // ---------------------------------------------------------------

    /** Builds a simple action with an empty payload (sufficient for HIT/STAND/SURRENDER). */
    private GameAction buildAction(ActionType type, Intent intent) {
        ActionPayload payload = buildPayload(Optional.empty(), Optional.empty(), Optional.empty());
        return new GameAction() {
            @Override public String playerId()       { return playerId; }
            @Override public ActionType type()       { return type; }
            @Override public ActionPayload payload() { return payload; }
        };
    }

    private ActionPayload buildPayload(
            Optional<Integer> bet,
            Optional<Integer> sideBet,
            Optional<String>  handId
    ) {
        return new ActionPayload() {
            @Override public Optional<Integer> betAmount()       { return bet; }
            @Override public Optional<Integer> sideBetAmount()   { return sideBet; }
            @Override public Optional<String>  targetHandId()    { return handId; }
            @Override public Map<String, Object> rawAttributes() { return Map.of(); }
        };
    }

    private static GameEvent turnChangedEvent(String playerId, String handId) {
        return new GameEvent() {
            @Override public String key() { return "TURN_CHANGED"; }
            @Override public Map<String, Object> payload() {
                return Map.of("activePlayerId", playerId, "activeHandId", handId);
            }
        };
    }

    private void showToast(String message) {
        // Placeholder: real impl delegates to a JavaFX ToastController.
        LOG.info("[TOAST] {}", message);
    }

    // UC-15 helper: Pair detection logic called inside GameRules.validateAction.
    // Shown here to illustrate the deck-agnostic approach (no hardcoded "rank").
    static boolean hasPairByAttribute(HandState hand, String attributeKey) {
        List<CardInstance> cards = hand.cards();
        if (cards.size() != 2) return false;
        Object v1 = cards.get(0).attributes().get(attributeKey);
        Object v2 = cards.get(1).attributes().get(attributeKey);
        return v1 != null && v1.equals(v2);
    }
}
