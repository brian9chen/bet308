package oogasalad.model.player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import oogasalad.model.api.CardContainer;
import oogasalad.model.api.exceptions.InsufficientFundsException;
import oogasalad.model.data.Card;

/**
 * Abstract base class serving as a transactional wallet and a multi-hand manager.
 * Completely decoupled from genre-specific logic.
 *
 * @author Michael Setji
 */
public abstract class Player {

    private final String name;
    private final List<CardContainer> hands;
    private int chipBalance;

    /**
     * Initializes a base player entity.
     *
     * @param name identity of the actor.
     * @param initialBalance starting ledger amount.
     */
    public Player(String name, int initialBalance) {
        if (initialBalance < 0) {
            throw new IllegalArgumentException("Starting balance must be non-negative");
        }
        this.name = name;
        this.hands = new ArrayList<>();
        this.chipBalance = initialBalance;
    }

    /**
     * Retrieves the actor identity string.
     *
     * @return name assigned to player.
     */
    public String getName() {
        return name;
    }

    /**
     * Checks the current ledger standing.
     *
     * @return integer amount of chips available.
     */
    public int getBalance() {
        return chipBalance;
    }

    /**
     * Deposits specified currency into player's ledger. Handled atomically.
     *
     * @param amount positive integer representing winnings or buy-in.
     */
    public void deposit(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Cannot deposit negative amounts");
        }
        this.chipBalance += amount;
    }

    /**
     * Deducts ledger balance. Handled atomically.
     *
     * @param amount positive integer to withdraw.
     * @throws InsufficientFundsException if attempting to withdraw more than the available ledger.
     */
    public void withdraw(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Cannot withdraw negative amounts");
        }
        if (!canAfford(amount)) {
            throw new InsufficientFundsException("Wallet does not contain requested funds");
        }
        this.chipBalance -= amount;
    }

    /**
     * Determines if requested capital exists in the ledger.
     *
     * @param amount threshold to test.
     * @return true if the balance manages the threshold.
     */
    public boolean canAfford(int amount) {
        return this.chipBalance >= amount;
    }

    /**
     * Tracks a new hand instance for the player (e.g., initial deal or post-split).
     *
     * @param hand external container to track under this player's ownership.
     */
    public void addHand(CardContainer hand) {
        this.hands.add(hand);
    }

    /**
     * Returns the number of hands the player currently possesses.
     *
     * @return count of managed hands.
     */
    public int getNumberOfHands() {
        return this.hands.size();
    }

    /**
     * Adds a card to the specified CardContainer (delegation, no exposure).
     *
     * @param handIndex index of the container to modify.
     * @param card object to append.
     */
    public void receiveCard(int handIndex, Card card) {
        getHand(handIndex).addCard(card);
    }

    /**
     * Returns count of cards in the specified hand (delegates to container).
     *
     * @param handIndex target hand index.
     * @return length of target count.
     */
    public int getHandSize(int handIndex) {
        return getHand(handIndex).size();
    }

    /**
     * Returns an unmodifiable iterator/collection of cards for rendering.
     *
     * @param handIndex target container index.
     * @return sealed iterator view.
     */
    public Iterable<Card> getUnmodifiableHand(int handIndex) {
        List<Card> listCopy = new ArrayList<>();
        for(Card c : getHand(handIndex)) {
            listCopy.add(c);
        }
        return Collections.unmodifiableList(listCopy);
    }

    /**
     * Internal abstraction for hand retrieval to enforce boundary bounds.
     */
    private CardContainer getHand(int index) {
        if (index < 0 || index >= hands.size()) {
            throw new IndexOutOfBoundsException("Invalid hand index: " + index);
        }
        return hands.get(index);
    }
}
