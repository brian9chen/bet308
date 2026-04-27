package oogasalad.usecases;

// ============================================================
// USE CASE FILE: Card & Deck Rendering – JavaFX UI (Ashley Ruan)
// Covers: UC-25 (Render Card Face-Up), UC-26 (Render Card Face-Down),
//         UC-27 (Animate Card Deal), UC-28 (Fan Cards in Hand Zone),
//         UC-29 (Highlight Active Player), UC-30 (Responsive Table Layout)
//
// APIs used:
//   - oogasalad.api.ui.rendering  (TableUiAdapter, ZoneViewFactory, ZoneView,
//                                   CardView, CardImageResolver, ImageSource,
//                                   AnimationController, ActionEnablementController)
//   - oogasalad.api.model         (GameState, GamePhase, ZoneState, CardInstance)
//   - oogasalad.api.plugin        (EventBus, EventSubscription, GameEvent)
// ============================================================

import oogasalad.api.model.*;
import oogasalad.api.plugin.*;
import oogasalad.api.ui.rendering.*;

import java.util.*;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * CardRenderingUseCase demonstrates how the JavaFX UI layer uses the rendering APIs
 * to draw cards, animate deals, fan hands, and highlight the active player.
 *
 * All inner classes are lightweight stubs; the real JavaFX implementations
 * extend Node/StackPane/etc. and call Platform.runLater() for animations.
 *
 * Note: this class deliberately contains NO game logic – rules and engine APIs
 * are not imported here, consistent with the design rule "UI reads the model
 * and sends actions; it doesn't contain actual game rules."
 */
public class UC_CardRendering_AshleyRuan {

    private static final Logger LOG = LogManager.getLogger(UC_CardRendering_AshleyRuan.class);

    // ---------------------------------------------------------------
    // Shared infrastructure references (injected by the main controller)
    // ---------------------------------------------------------------
    private final CardImageResolver imageResolver;
    private final AnimationController animator;
    private final ActionEnablementController enablement;
    private final ZoneViewFactory zoneViewFactory;
    private final EventBus eventBus;

    // Live map: zoneName → ZoneView (built during renderInitialLayout).
    private final Map<String, ZoneView> zoneViews = new HashMap<>();
    // Live map: instanceId → CardView (for quick lookup during animations).
    private final Map<String, CardView> cardViewCache = new HashMap<>();

    public UC_CardRendering_AshleyRuan(
            CardImageResolver imageResolver,
            AnimationController animator,
            ActionEnablementController enablement,
            ZoneViewFactory zoneViewFactory,
            EventBus eventBus
    ) {
        this.imageResolver  = imageResolver;
        this.animator       = animator;
        this.enablement     = enablement;
        this.zoneViewFactory = zoneViewFactory;
        this.eventBus       = eventBus;
    }

    // ---------------------------------------------------------------
    // UC-30 – Responsive Table Layout
    // ---------------------------------------------------------------

    /**
     * Called once by TableUiAdapter.renderInitialLayout() when the scene first loads.
     *
     * Collaboration:
     *   GameState.zones()            → list of every zone (DRAW, DISCARD, P1_HAND, …)
     *   ZoneViewFactory.createZoneView() → builds the JavaFX region for each zone
     *                                      (PILE → StackPane, HAND → HBox with fan logic)
     *   layoutHints                  → percentage anchors read from GameSpec.zones() metadata
     *
     * UC-30: AnchorPane with percentage-based anchors means resizing the window
     * reflows every zone without overlap. Minimum window size is enforced separately
     * in the Stage configuration (1024×768).
     */
    public void renderInitialLayout(GameState state) {
        for (ZoneState zone : state.zones()) {
            // Layout hints are sourced from ZoneDef metadata authored in GameSpec.
            // Simple example: {x: "10%", y: "5%", w: "30%", h: "40%"}
            Map<String, Object> hints = defaultLayoutHintsFor(zone);
            ZoneView view = zoneViewFactory.createZoneView(zone, hints);
            zoneViews.put(zone.zoneName(), view);
            // Real impl: parentPane.getChildren().add((Node) view);
        }
    }

    // ---------------------------------------------------------------
    // UC-25 + UC-26 – Render cards face-up or face-down
    // ---------------------------------------------------------------

    /**
     * Renders all cards currently in a zone.  Called by refreshFromModel().
     *
     * Collaboration:
     *   ZoneState.cards()              → current card list
     *   CardInstance.faceUp()          → UC-25 vs UC-26 branch
     *   CardImageResolver.resolveFaceUp() → looks up image by card attributes (deck-agnostic)
     *   CardImageResolver.faceDownBackImage() → card back asset
     *   CardView.setFaceUp()           → passes the flag to the JavaFX node
     *   CardView.setCardId()           → lets the node load the correct image texture
     */
    public void renderZone(ZoneState zone) {
        ZoneView view = zoneViews.get(zone.zoneName());
        if (view == null) return;

        List<CardView> cardViews = new ArrayList<>();
        for (CardInstance card : zone.cards()) {
            CardView cv = getOrCreateCardView(card);

            if (card.faceUp()) {
                // UC-25: Resolve and display the face-up image.
                Optional<ImageSource> img = imageResolver.resolveFaceUp(card);
                cv.setFaceUp(true);
                cv.setCardId(card.cardId());
                // showCardRankAndSuitIfSupported(): standard decks show rank labels;
                // UNO/custom decks may omit them.
                if (img.isPresent()) {
                    cv.showCardRankAndSuitIfSupported();
                } else {
                    // Fallback: render attributes as text if no image asset exists.
                    cv.hideRankAndSuitIfUnsupported();
                }
            } else {
                // UC-26: Dealer hole card – show back image, hide identity.
                cv.setFaceUp(false);
                ImageSource back = imageResolver.faceDownBackImage();
                cv.setCardId(back.uri()); // uri used by the JavaFX ImageView
            }

            cardViews.add(cv);
        }

        // UC-28: Fan layout logic lives inside ZoneView.renderCards().
        // The implementation calculates overlap offset based on card count.
        view.renderCards(cardViews);
    }

    // ---------------------------------------------------------------
    // UC-27 – Animate card deal
    // ---------------------------------------------------------------

    /**
     * Subscribed to "CARD_DEALT" events from the EventBus.
     *
     * Collaboration:
     *   GameEvent.payload()            → {instanceId, fromZone, toZone}
     *   cardViewCache                  → look up the CardView node
     *   AnimationController.animateDeal() → TranslateTransition 300ms ease-out
     *
     * Cards are dealt sequentially: the engine emits one "CARD_DEALT" per card
     * with a stagger (150ms) handled either by the engine emitting them via a
     * Timeline or by this listener queuing them into an AnimationQueue.
     */
    public EventSubscription subscribeToCardDealt() {
        return eventBus.subscribe("CARD_DEALT", event -> {
            Map<String, Object> payload = event.payload();
            String instanceId = (String) payload.get("instanceId");
            String fromZone   = (String) payload.get("fromZone");
            String toZone     = (String) payload.get("toZone");

            CardView cv = cardViewCache.get(instanceId);
            if (cv == null) return; // card view not yet created; will render on next refresh

            // UC-27: TranslateTransition from deck position to hand position.
            animator.animateDeal(cv, fromZone, toZone);
        });
    }

    /**
     * Subscribed to "CARD_REVEALED" events (dealer hole card flip).
     *
     * Collaboration:
     *   CardView.setFaceUp(true)       → triggers CSS RotateTransition via the node's style
     *   AnimationController.flip()     → drives the flip animation (UC-19 / UC-26)
     */
    public EventSubscription subscribeToCardRevealed() {
        return eventBus.subscribe("CARD_REVEALED", event -> {
            String instanceId = (String) event.payload().get("instanceId");
            CardView cv = cardViewCache.get(instanceId);
            if (cv == null) return;
            cv.setFaceUp(true);
            animator.flip(cv);
        });
    }

    // ---------------------------------------------------------------
    // UC-28 – Fan cards in hand zone (inside ZoneView implementation)
    // ---------------------------------------------------------------

    /**
     * Stub ZoneView for a HAND zone that fans cards horizontally.
     *
     * The real implementation extends an HBox or Pane and overrides renderCards().
     * Shown here as an inner class to illustrate the fan layout formula.
     */
    static class FanHandZoneView implements ZoneView {
        private final String name;
        private static final int BASE_OVERLAP_PX = 30;
        private static final int MAX_CARDS_BEFORE_SCALE = 5;

        FanHandZoneView(String name) { this.name = name; }

        @Override public String zoneName() { return name; }

        /**
         * UC-28: Recalculates horizontal overlap so all cards stay within zone bounds.
         */
        @Override
        public void renderCards(List<CardView> cardViews) {
            int count = cardViews.size();
            // UC-28: If > 5 cards, scale overlap down proportionally.
            int overlap = count > MAX_CARDS_BEFORE_SCALE
                    ? BASE_OVERLAP_PX * MAX_CARDS_BEFORE_SCALE / count
                    : BASE_OVERLAP_PX;

            for (int i = 0; i < count; i++) {
                int xOffset = i * overlap;
                // Real impl: ((Node) cardViews.get(i)).setTranslateX(xOffset);
                LOG.info("[FAN] card {} at x={}", i, xOffset);
            }
        }

        @Override
        public void setActiveHighlight(boolean active) {
            // UC-29: CSS -fx-border-color applied; real impl sets a style class.
            LOG.info("[HIGHLIGHT] {} active={}", name, active);
        }
    }

    // ---------------------------------------------------------------
    // UC-29 – Highlight active player
    // ---------------------------------------------------------------

    /**
     * Subscribed to "TURN_CHANGED" events.
     *
     * Collaboration:
     *   GameEvent.payload() {activePlayerId} → identify new active player
     *   ZoneView.setActiveHighlight(true/false) → CSS border on each zone
     *   ActionEnablementController.setActivePlayer() → enables buttons for active player
     */
    public EventSubscription subscribeToTurnChanged() {
        return eventBus.subscribe("TURN_CHANGED", event -> {
            String activePlayerId = (String) event.payload().get("activePlayerId");

            // UC-29: Dim all zones, then highlight only the active player's zones.
            for (Map.Entry<String, ZoneView> entry : zoneViews.entrySet()) {
                String zoneName = entry.getKey();
                boolean isActiveZone = zoneName.startsWith(activePlayerId + "_");
                entry.getValue().setActiveHighlight(isActiveZone);
            }

            // UC-29: Enable/disable action buttons via the controller.
            enablement.setActivePlayer(activePlayerId);
        });
    }

    /**
     * Subscribed to "PHASE_CHANGED" events so the adapter can show/hide controls.
     *
     * Collaboration:
     *   GamePhase                      → determines which button groups are visible
     *   TableUiAdapter.onPhaseChanged() → the real adapter method called here for clarity
     */
    public EventSubscription subscribeToPhaseChanged() {
        return eventBus.subscribe("PHASE_CHANGED", event -> {
            String phaseName = (String) event.payload().get("phase");
            GamePhase phase = GamePhase.valueOf(phaseName);
            onPhaseChanged(phase);
        });
    }

    /**
     * UC-30 / UC-29: Adjust which UI controls are visible per phase.
     * (This mirrors TableUiAdapter.onPhaseChanged().)
     */
    public void onPhaseChanged(GamePhase phase) {
        switch (phase) {
            case BETTING -> LOG.info("[UI] Show bet controls; hide action buttons");
            case PLAYER_TURN -> LOG.info("[UI] Show Hit/Stand/Split; hide bet controls");
            case DEALER_TURN -> LOG.info("[UI] Disable all player buttons");
            case ROUND_RESOLVED -> LOG.info("[UI] Show Next Round button; show summary overlay");
        }
    }

    // ---------------------------------------------------------------
    // Private helpers
    // ---------------------------------------------------------------

    private CardView getOrCreateCardView(CardInstance card) {
        return cardViewCache.computeIfAbsent(card.instanceId(), id -> new CardView() {
            private boolean faceUp = card.faceUp();
            private String cardId  = card.cardId();

            @Override public String instanceId()              { return id; }
            @Override public void setFaceUp(boolean up)       { this.faceUp = up; }
            @Override public void setCardId(String cid)       { this.cardId = cid; }
            @Override public void showCardRankAndSuitIfSupported() {
                LOG.info("[CARD] showing rank/suit for {}", cardId);
            }
            @Override public void hideRankAndSuitIfUnsupported() {
                LOG.info("[CARD] no rank/suit labels for {}", cardId);
            }
        });
    }

    /** UC-30: Default layout hints derived from zone type (real impl reads GameSpec.ZoneDef). */
    private Map<String, Object> defaultLayoutHintsFor(ZoneState zone) {
        return switch (zone.type()) {
            case DRAW_PILE    -> Map.of("x", "5%",  "y", "40%", "w", "8%",  "h", "15%");
            case DISCARD_PILE -> Map.of("x", "15%", "y", "40%", "w", "8%",  "h", "15%");
            case HAND         -> Map.of("x", "25%", "y", "60%", "w", "50%", "h", "25%");
            case GRID         -> Map.of("x", "25%", "y", "10%", "w", "50%", "h", "40%");
        };
    }
}
