package oogasalad.model.player;

import oogasalad.model.api.PlayerActionStrategy;
import oogasalad.model.api.GameStateView;

/**
 * Procedural actor utilizing a data-driven strategy to resolve intent.
 *
 * @author Michael Setji
 */
public class AIPlayer extends Player {

    private PlayerActionStrategy strategy;

    /**
     * Constructs the AI instance bound to a specific resolution strategy.
     *
     * @param name actor entity tag.
     * @param initialBalance initial funds parameter.
     * @param strategy defined behavioral mapping.
     */
    public AIPlayer(String name, int initialBalance, PlayerActionStrategy strategy) {
        super(name, initialBalance);
        this.strategy = strategy;
    }

    /**
     * Calculates the intended action for the current turn frame.
     *
     * @param view current read-only perception of truth.
     * @return identified goal sequence (e.g. "HIT").
     */
    public String determineAction(GameStateView view) {
        return strategy.decideAction(view);
    }
}
