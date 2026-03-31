package oogasalad.model.api;

/**
 * Strategy contract for determining a player's intent given a state configuration.
 *
 * @author Michael Setji
 */
public interface PlayerActionStrategy {

    /**
     * Resolves the ideal action intent based exclusively on the current game reality.
     * 
     * @param state encapsulated view of the board dynamics.
     * @return resolved action intent (e.g. "HIT", "STAND").
     */
    String decideAction(GameStateView state);
}
