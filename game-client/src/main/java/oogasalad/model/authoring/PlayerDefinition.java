package oogasalad.model.authoring;

/**
 * Defines a player or player template. Static players (like a dealer) are defined with a fixed id.
 * A player template provides defaults for dynamically added human players.
 *
 * @param id player identifier, or {@code null} for templates
 * @param role descriptive role name (e.g. {@code "Dealer"}, {@code "Player"})
 * @param type player type: {@code "human"}, {@code "ai"}, or {@code "llm"}
 * @param balance starting chip balance
 * @author Michael Lei
 */
public record PlayerDefinition(
    String id,
    String role,
    String type,
    int balance
) {}
