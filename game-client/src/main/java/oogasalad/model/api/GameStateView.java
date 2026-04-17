package oogasalad.model.api;

/**
 * Read-only abstraction of the authoritative match.
 * Hides mutable operations from strategies and AI.
 *
 * @author Michael Setji
 */
public interface GameStateView {
    
    // Abstract representation of the rules / state.
    // Further refinement of this table view handles specific phase checking.
}
