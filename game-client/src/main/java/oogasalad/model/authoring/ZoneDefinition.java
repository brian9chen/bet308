package oogasalad.model.authoring;

import java.util.Map;

/**
 * Defines a card zone — a named container that holds card instances at runtime. Hands, draw piles,
 * discard piles, and community boards are all zones.
 *
 * @param id zone key used in gameflow references
 * @param owner player id that owns this zone, or {@code null} for shared zones
 * @param visibility per-position visibility rules (e.g. {@code {"default": "faceDown"}})
 * @param ordering structural ordering: {@code "stack"}, {@code "list"}, etc.
 * @param perPlayer if true, one instance of this zone is created per non-dealer player at runtime
 *                  with the id pattern {@code <id>_<playerId>}
 * @author Michael Lei
 */
public record ZoneDefinition(
    String id,
    String owner,
    Map<String, String> visibility,
    String ordering,
    boolean perPlayer
) {}
