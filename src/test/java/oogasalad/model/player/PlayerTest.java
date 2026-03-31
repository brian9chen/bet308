package oogasalad.model.player;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Iterator;
import oogasalad.model.api.CardContainer;
import oogasalad.model.api.exceptions.InsufficientFundsException;
import oogasalad.model.data.Card;
import oogasalad.model.data.Hand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Validates fully encapsulated transactional Wallet boundary conditions
 * and multi-hand abstraction functionality on the Player model.
 * 
 * @author Michael Setji
 */
public class PlayerTest {

    private Player player;

    @BeforeEach
    void setUp() {
        player = new HumanPlayer("TestPlayer", 100);
    }

    @Test
    void testDepositValidAmountIncreasesBalance() {
        player.deposit(50);
        assertEquals(150, player.getBalance());
    }

    @Test
    void testDepositZeroMaintainsBalance() {
        assertDoesNotThrow(() -> player.deposit(0));
        assertEquals(100, player.getBalance());
    }

    @Test
    void testWithdrawValidAmountDecreasesBalance() {
        player.withdraw(40);
        assertEquals(60, player.getBalance());
    }

    @Test
    void testWithdrawZeroMaintainsBalance() {
        assertDoesNotThrow(() -> player.withdraw(0));
        assertEquals(100, player.getBalance());
    }

    @Test
    void testWithdrawExactBalanceDepletesWallet() {
        player.withdraw(100);
        assertEquals(0, player.getBalance());
    }

    @Test
    void testWithdrawOverdraftThrowsExceptionAndMaintainsBalance() {
        assertThrows(InsufficientFundsException.class, () -> player.withdraw(101));
        assertEquals(100, player.getBalance());
    }

    @Test
    void testWithdrawNegativeAmountThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> player.withdraw(-10));
        assertEquals(100, player.getBalance());
    }

    @Test
    void testDepositNegativeAmountThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> player.deposit(-10));
        assertEquals(100, player.getBalance());
    }

    @Test
    void testCanAffordIdentifiesValidFunds() {
        assertTrue(player.canAfford(50));
        assertTrue(player.canAfford(100));
        assertFalse(player.canAfford(101));
    }

    @Test
    void testMultiHandAdditionAndCardReceiving() {
        CardContainer firstHand = new Hand();
        CardContainer secondHand = new Hand();
        
        player.addHand(firstHand);
        player.addHand(secondHand);
        
        assertEquals(2, player.getNumberOfHands());
        
        Card dummyCard1 = new Card("hearts_ace", "Hearts", "Ace", null);
        Card dummyCard2 = new Card("spades_10", "Spades", "Ten", null);

        player.receiveCard(0, dummyCard1);
        player.receiveCard(1, dummyCard2);

        assertEquals(1, player.getHandSize(0));
        assertEquals(1, player.getHandSize(1));
    }

    @Test
    void testUnmodifiableHandIteration() {
        CardContainer hand = new Hand();
        player.addHand(hand);

        Card dummyCard = new Card("hearts_ace", "Hearts", "Ace", null);
        player.receiveCard(0, dummyCard);

        Iterable<Card> iterable = player.getUnmodifiableHand(0);
        Iterator<Card> iterator = iterable.iterator();
        
        assertTrue(iterator.hasNext());
        assertEquals(dummyCard, iterator.next());
        
        assertThrows(UnsupportedOperationException.class, iterator::remove);
    }
}
