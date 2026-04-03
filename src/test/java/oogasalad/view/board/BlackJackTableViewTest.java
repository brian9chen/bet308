package oogasalad.view.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.RoundResult;
import oogasalad.model.rules.blackjack.BlackjackRuleFactory;

import java.util.List;
import javafx.application.Platform;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import oogasalad.model.data.Card;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.cards.StandardPlayingCards;
import oogasalad.model.table.RulesTableState;
import oogasalad.view.card.CardView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Tests the BlackJackTableView class.
 * 
 * @author Brian Chen
 */
class BlackJackTableViewTest {

  /** Deal animations use timelines; disable so assertions see final card nodes immediately. */
  private static BlackJackTableView tableView(RulesTableState table, double width) {
    BlackJackTableView v = new BlackJackTableView(table, width);
    v.setDealAnimationsEnabled(false);
    return v;
  }

  private static BlackJackTableView tableView(RulesTableState table) {
    BlackJackTableView v = new BlackJackTableView(table);
    v.setDealAnimationsEnabled(false);
    return v;
  }

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  private static RulesTableState blackjackTwoSeats() {
    return new RulesTableState(List.of("alpha", "beta"), 1000);
  }

  private static List<Card> freshSlice(int n) {
    return StandardPlayingCards.singleDeckOrdered().subList(0, n);
  }

  @Test
  void constructor_createsDealerHandViewAndRowForEachSeat() {
    RulesTableState table = blackjackTwoSeats();
    BlackJackTableView view = tableView(table, 50);
    assertNotNull(view.getDealerHandView());
    assertNotNull(view.getPlayerHandView("alpha"));
    assertNotNull(view.getPlayerHandView("beta"));
    assertEquals(50, view.getCardFitWidth(), 1e-9);
  }

  @Test
  void constructor_copiesSeatOrderAtLeastOnePlayerFromRulesTableState() {
    RulesTableState table = new RulesTableState(List.of("solo"), 500);
    assertNotNull(tableView(table).getPlayerHandView("solo"));
  }

  @Test
  void constructor_rejectsNullTable() {
    assertThrows(NullPointerException.class, () -> new BlackJackTableView(null, 40));
  }

  @Test
  void refreshBlackjack_rejectsNullTable() {
    BlackJackTableView view = tableView(new RulesTableState(List.of("p"), 100), 40);
    assertThrows(
        NullPointerException.class, () -> view.refreshBlackjack(null, false));
  }

  @Test
  void refreshBlackjack_playerHandsAndLabelsMatchState() {
    RulesTableState table = new RulesTableState(List.of("p1"), 900);
    table.setBet("p1", 100);
    table.addBalance("p1", -100);

    List<Card> slice = freshSlice(6);
    Hand player = table.playerHand("p1");
    player.addCard(slice.get(0));
    player.addCard(slice.get(1));
    Hand dealer = table.dealerHand();
    dealer.addCard(slice.get(2));
    dealer.addCard(slice.get(3));

    BlackJackTableView view = tableView(table, 44);
    view.refreshBlackjack(table, true);

    HandView ph = view.getPlayerHandView("p1");
    assertEquals(2, ph.getChildren().size());
    assertEquals(slice.get(0).getId(), ((CardView) ph.getChildren().get(0)).getCard().getId());
    assertTrue(((CardView) ph.getChildren().get(1)).isFaceUp());

    HandView dh = view.getDealerHandView();
    assertEquals(2, dh.getChildren().size());
    assertTrue(((CardView) dh.getChildren().get(0)).isFaceUp());
    assertFalse(((CardView) dh.getChildren().get(1)).isFaceUp(), "hole hidden");

    VBox playerArea =
        (VBox) view.getChildren().get(BlackJackTableView.ROOT_CHILD_INDEX_PLAYER_AREA);
    HBox playerRow = (HBox) playerArea.getChildren().getFirst();
    Label info = (Label) playerRow.getChildren().getFirst();
    String text = info.getText();
    assertTrue(text.contains("p1"));
    assertTrue(text.contains("Bet: 100"));
    assertTrue(text.contains("Chips: 800"));
  }

  @Test
  void refreshBlackjack_dealerHoleRevealed_allDealerCardsFaceUp() {
    RulesTableState table = new RulesTableState(List.of("p1"), 1000);
    List<Card> slice = freshSlice(4);
    Hand dealer = table.dealerHand();
    dealer.addCard(slice.get(0));
    dealer.addCard(slice.get(1));

    BlackJackTableView view = tableView(table, 40);
    view.refreshBlackjack(table, false);

    HandView dh = view.getDealerHandView();
    assertTrue(((CardView) dh.getChildren().get(0)).isFaceUp());
    assertTrue(((CardView) dh.getChildren().get(1)).isFaceUp());
  }

  @Test
  void refreshBlackjack_dealerSingleCard_alwaysFaceUpEvenWhenHoleHiddenFlag() {
    RulesTableState table = new RulesTableState(List.of("p1"), 1000);
    table.dealerHand().addCard(freshSlice(1).getFirst());

    BlackJackTableView view = tableView(table, 38);
    view.refreshBlackjack(table, true);

    assertEquals(1, view.getDealerHandView().getChildren().size());
    assertTrue(((CardView) view.getDealerHandView().getChildren().getFirst()).isFaceUp());
  }

  @Test
  void refreshBlackjack_extraDealerHitCardsStayFaceUpWithHiddenHole() {
    RulesTableState table = new RulesTableState(List.of("p1"), 1000);
    List<Card> slice = freshSlice(5);
    Hand dealer = table.dealerHand();
    dealer.addCard(slice.get(0));
    dealer.addCard(slice.get(1));
    dealer.addCard(slice.get(2));

    BlackJackTableView view = tableView(table, 36);
    view.refreshBlackjack(table, true);

    HandView dh = view.getDealerHandView();
    assertTrue(((CardView) dh.getChildren().get(0)).isFaceUp());
    assertFalse(((CardView) dh.getChildren().get(1)).isFaceUp());
    assertTrue(((CardView) dh.getChildren().get(2)).isFaceUp());
  }

  @Test
  void refreshBlackjack_allPlayersBust_revealsDealerHoleWithoutRevealChoreography() {
    List<Card> deck = StandardPlayingCards.singleDeckOrdered();
    int tenWithinSuit = 8;
    Card tenH = deck.get(0 * 13 + tenWithinSuit);
    Card tenD = deck.get(1 * 13 + tenWithinSuit);
    Card tenC = deck.get(2 * 13 + tenWithinSuit);

    RulesTableState table = new RulesTableState(List.of("p1"), 1000);
    table.dealerHand().addCard(deck.getFirst());
    table.dealerHand().addCard(deck.get(1));
    Hand player = table.playerHand("p1");
    player.addCard(tenH);
    player.addCard(tenD);
    player.addCard(tenC);

    BlackJackTableView view =
        new BlackJackTableView(table, 40, BlackjackRuleFactory.createDefault());
    view.refreshBlackjack(table, true, GamePhase.PLAYING);
    table.setPhase(GamePhase.RESOLUTION);
    view.refreshBlackjack(table, false, GamePhase.RESOLUTION);

    HandView dh = view.getDealerHandView();
    assertTrue(((CardView) dh.getChildren().get(1)).isFaceUp());
  }

  @Test
  void refreshBlackjack_standRevealChoreography_defersRoundResultLabel() {
    RulesTableState table = new RulesTableState(List.of("p1"), 1000);
    List<Card> slice = freshSlice(4);
    Hand dealer = table.dealerHand();
    dealer.addCard(slice.get(0));
    dealer.addCard(slice.get(1));
    table.setRoundResult("p1", new RoundResult(RoundResult.WIN, 10));

    BlackJackTableView view = new BlackJackTableView(table, 40);
    view.refreshBlackjack(table, true, GamePhase.PLAYING);

    table.setPhase(GamePhase.RESOLUTION);
    view.refreshBlackjack(table, false, GamePhase.RESOLUTION);

    VBox playerArea =
        (VBox) view.getChildren().get(BlackJackTableView.ROOT_CHILD_INDEX_PLAYER_AREA);
    HBox playerRow = (HBox) playerArea.getChildren().getFirst();
    Label resultLabel = (Label) playerRow.getChildren().getLast();
    assertFalse(resultLabel.isVisible(), "win text should not show until dealer reveal finishes");
  }

  @Test
  void refreshBlackjack_twoPlayersIndependentHands() {
    RulesTableState table = blackjackTwoSeats();
    List<Card> slice = freshSlice(8);
    table.playerHand("alpha").addCard(slice.get(0));
    table.playerHand("beta").addCard(slice.get(1));
    table.playerHand("beta").addCard(slice.get(2));

    BlackJackTableView view = tableView(table, 32);
    view.refreshBlackjack(table, false);

    assertEquals(1, view.getPlayerHandView("alpha").getChildren().size());
    assertEquals(2, view.getPlayerHandView("beta").getChildren().size());
  }
}
