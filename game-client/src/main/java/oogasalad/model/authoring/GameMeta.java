package oogasalad.model.authoring;

/**
 * Metadata about the authored game, used by the authoring UI and game selection screens.
 *
 * @param name display name of the game
 * @param description short description of the game
 * @param minPlayers minimum number of human players
 * @param maxPlayers maximum number of human players
 * @param category game category (e.g. "casino", "shedding", "matching")
 * @param icon icon file name or path
 * @author Michael Lei
 */
public record GameMeta(
    String name,
    String description,
    int minPlayers,
    int maxPlayers,
    String category,
    String icon
) {}
