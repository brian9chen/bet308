# UI Rendering

## Overview
This API covers what the JavaFX UI needs:
- render cards/zones and animate dealing
- show whose turn it is / enable buttons
- optional bots + hint features

The main rule is: UI reads the model and sends actions; it doesn’t contain actual game rules.

## Classes
```java
package oogasalad.api.ui.rendering;

import oogasalad.api.engine.GameSession;
import oogasalad.api.model.CardInstance;
import oogasalad.api.model.GamePhase;
import oogasalad.api.model.GameState;
import oogasalad.api.model.ZoneState;
import oogasalad.api.plugin.EventBus;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Adapter that binds a running session to UI components.
 *
 * The UI layer listens to engine events and calls these methods to update visuals.
 * The engine remains UI-framework agnostic.
 */
interface TableUiAdapter {
    void bind(GameSession session, EventBus eventBus);

    /** Initial render of static layout (zones, deck widget containers, etc.). */
    void renderInitialLayout(GameState state);

    /** Refresh dynamic visuals after a state change (cards moved, labels updated). */
    void refreshFromModel(GameState state);

    /** Called when the engine transitions phases so the UI can show/hide controls. */
    void onPhaseChanged(GamePhase phase);
}

/**
 * Factory that creates view objects for zones.
 * Implementations use `layoutHints` to position the view responsively.
 */
interface ZoneViewFactory {
    ZoneView createZoneView(ZoneState zone, Map<String, Object> layoutHints);
}

/**
 * A zone view represents a UI region capable of displaying a list of card instances.
 */
interface ZoneView {
    /** Name matching `ZoneState.zoneName()` so updates can be routed. */
    String zoneName();

    /** Update cards displayed in this zone. */
    void renderCards(List<CardView> cardViews);

    /** Optional visual highlight for the active player's zone. */
    void setActiveHighlight(boolean active);
}

/**
 * A view for a single card instance.
 *
 * The UI decides how to animate between locations; the rendering adapter controls behavior
 * via these view primitives.
 */
interface CardView {
    String instanceId();
    void setFaceUp(boolean faceUp);
    void setCardId(String cardId);
    void showCardRankAndSuitIfSupported();
    void hideRankAndSuitIfUnsupported();
}

/**
 * Resolves what image (or other asset) should be used to render a card.
 *
 * This is critical for custom decks where rank/suit may not exist.
 */
interface CardImageResolver {
    /** Face-up card image source; empty means “fallback rendering only”. */
    Optional<ImageSource> resolveFaceUp(CardInstance card);

    /** Card-back image source for face-down cards. */
    ImageSource faceDownBackImage();
}

/**
 * Generic image reference that the implementation can map to a JavaFX `Image`, file path, etc.
 */
interface ImageSource {
    String uri();
}

/**
 * Provides animation scheduling for dealing, flipping, and other timed transitions.
 */
interface AnimationController {
    void animateDeal(CardView card, String fromZoneName, String toZoneName);
    void flip(CardView card);
}

interface ActionEnablementController {
    void setActivePlayer(String activePlayerId);
}
```


## Details
### Rendering use cases
- Custom card face-up: `CardImageResolver.resolveFaceUp(card)` maps a card to an image source; rank labels are optional.
- Card face-down: UI renders the card back image and keeps it face-down until reveal.
- Dealer reveal: UI flips the dealer card and redraws.
- Animate dealing: UI animates a card moving from deck to hand.
- Fan layout: the hand view lays out cards with overlap; if there are many cards, it overlaps more.
- Highlight active player: UI highlights the active zone and enables buttons.
- Responsive layout: `TableUiAdapter.renderInitialLayout` uses zone metadata and layout hints so resizing reflows table elements.



