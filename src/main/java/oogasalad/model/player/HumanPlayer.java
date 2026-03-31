package oogasalad.model.player;

/**
 * Concrete entity representing a standard human user interacting via the controller/UI.
 *
 * @author Michael Setji
 */
public class HumanPlayer extends Player {

    /**
     * Instantiates a generic human user with a starting ledger.
     *
     * @param name identity string.
     * @param initialBalance starting monetary balance.
     */
    public HumanPlayer(String name, int initialBalance) {
        super(name, initialBalance);
    }
}
