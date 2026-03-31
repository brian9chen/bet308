package oogasalad.view.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import javafx.application.Platform;
import javafx.scene.layout.HBox;
import oogasalad.model.data.Card;
import oogasalad.model.data.Pile;
import oogasalad.model.rules.cards.StandardPlayingCards;
import oogasalad.view.card.CardView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;


/**
 * Tests the PileView class.
 * 
 * @author Brian Chen
 */
class PileViewTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  private static List<Card> sampleCards(int n) {
    return StandardPlayingCards.singleDeckOrdered().subList(0, n);
  }

  private static List<CardView> cardViewsInOrder(PileView pileView) {
    var children = pileView.getChildren();
    if (children.isEmpty()) {
      return List.of();
    }
    if (pileView.getDisplayStyle() == PileView.DisplayStyle.SPREAD) {
      var row = assertInstanceOf(HBox.class, children.getFirst());
      return row.getChildren().stream().map(n -> assertInstanceOf(CardView.class, n)).toList();
    }
    return children.stream().map(n -> assertInstanceOf(CardView.class, n)).toList();
  }

  @Test
  void setFromPile_empty_clearsChildren() {
    PileView view = new PileView(50);
    view.setFromPile(new Pile());
    assertTrue(view.getChildren().isEmpty());
  }

  @Test
  void setFromPile_stacked_reflectsFaceOrientationPerEntry() {
    List<Card> cards = sampleCards(2);
    Pile pile = new Pile();
    pile.addToTop(cards.get(0), true);
    pile.addToTop(cards.get(1), false);

    PileView view = new PileView(48);
    view.setDisplayStyle(PileView.DisplayStyle.STACKED);
    view.setFromPile(pile);

    List<CardView> nodes = cardViewsInOrder(view);
    assertEquals(2, nodes.size());
    assertTrue(nodes.get(0).isFaceUp());
    assertEquals(cards.get(0).getId(), nodes.get(0).getCard().getId());

    assertFalse(nodes.get(1).isFaceUp());
    assertEquals(cards.get(1).getId(), nodes.get(1).getCard().getId());

    assertEquals(cards.get(0).getId(), nodes.getFirst().getCard().getId(), "bottom of pile first");
    assertEquals(cards.get(1).getId(), nodes.getLast().getCard().getId(), "top of pile last child");
  }

  @Test
  void setFromPile_spread_wrapsHBoxWithSameOrderAndFaces() {
    List<Card> cards = sampleCards(3);
    Pile pile = new Pile();
    pile.addToBottom(cards.get(0), true);
    pile.addToTop(cards.get(1), false);
    pile.addToTop(cards.get(2), true);

    PileView view = new PileView(44);
    view.setDisplayStyle(PileView.DisplayStyle.SPREAD);
    view.setFromPile(pile);

    assertEquals(1, view.getChildren().size());
    List<CardView> nodes = cardViewsInOrder(view);
    assertEquals(3, nodes.size());
    assertEquals(cards.get(0).getId(), nodes.get(0).getCard().getId());
    assertTrue(nodes.get(0).isFaceUp());
    assertFalse(nodes.get(1).isFaceUp());
    assertTrue(nodes.get(2).isFaceUp());
  }

  @Test
  void setEntries_bottomIndexLeft_spread() {
    Card a = sampleCards(1).getFirst();
    Card b = sampleCards(2).get(1);
    PileView view = new PileView(40);
    view.setDisplayStyle(PileView.DisplayStyle.SPREAD);
    view.setEntries(List.of(new Pile.Entry(a, true), new Pile.Entry(b, true)));
    List<CardView> nodes = cardViewsInOrder(view);
    assertEquals(a.getId(), nodes.get(0).getCard().getId());
    assertEquals(b.getId(), nodes.get(1).getCard().getId());
  }

  @Test
  void setCardsFaceUp_delegatesToEntriesAllFaceUp() {
    List<Card> three = sampleCards(3);
    PileView view = new PileView(36);
    view.setCardsFaceUp(three);
    List<CardView> nodes = cardViewsInOrder(view);
    assertEquals(3, nodes.size());
    for (CardView cv : nodes) {
      assertTrue(cv.isFaceUp());
    }
    for (int i = 0; i < 3; i++) {
      assertEquals(three.get(i).getId(), nodes.get(i).getCard().getId());
    }
  }

  @Test
  void setCardsFaceUp_rejectsNullElement() {
    PileView view = new PileView(30);
    List<Card> withNull = new ArrayList<>();
    withNull.add(sampleCards(1).getFirst());
    withNull.add(null);
    assertThrows(NullPointerException.class, () -> view.setCardsFaceUp(withNull));
  }

  @Test
  void topOfStackIsLastChild_zOrderForStacked() {
    List<Card> c = sampleCards(4);
    Pile pile = new Pile();
    for (Card card : c) {
      pile.addToTop(card, true);
    }
    PileView view = new PileView(42);
    view.setDisplayStyle(PileView.DisplayStyle.STACKED);
    view.setFromPile(pile);
    var children = view.getChildren();
    assertEquals(c.getLast().getId(), ((CardView) children.getLast()).getCard().getId());
  }

  @Test
  void clearPile_removesNodes() {
    PileView view = new PileView(35);
    view.setFromPile(singleCardPile());
    view.clearPile();
    assertTrue(view.getChildren().isEmpty());
  }

  @Test
  void setFromPile_nullThrows() {
    assertThrows(NullPointerException.class, () -> new PileView(50).setFromPile(null));
  }

  @Test
  void setEntries_nullThrows() {
    assertThrows(NullPointerException.class, () -> new PileView(50).setEntries(null));
  }

  @ParameterizedTest
  @EnumSource(PileView.DisplayStyle.class)
  void displayStyle_roundTrip(PileView.DisplayStyle style) {
    PileView view = new PileView(38);
    view.setDisplayStyle(style);
    assertEquals(style, view.getDisplayStyle());
  }

  @Test
  void switchingStyle_requiresRefresh_toChangeLayout() {
    Pile pile = singleCardPile();
    PileView view = new PileView(48);
    view.setDisplayStyle(PileView.DisplayStyle.STACKED);
    view.setFromPile(pile);
    assertInstanceOf(CardView.class, view.getChildren().getFirst());

    view.setDisplayStyle(PileView.DisplayStyle.SPREAD);
    assertInstanceOf(CardView.class, view.getChildren().getFirst());

    view.setFromPile(pile);
    assertInstanceOf(HBox.class, view.getChildren().getFirst());
  }

  @Test
  void stackedTranslatesIncreaseWithIndex() {
    List<Card> cards = sampleCards(3);
    Pile pile = new Pile();
    pile.addToBottom(cards.get(0), true);
    pile.addToTop(cards.get(1), true);
    pile.addToTop(cards.get(2), true);

    PileView view = new PileView(40, 3, 4, 20);
    view.setDisplayStyle(PileView.DisplayStyle.STACKED);
    view.setFromPile(pile);

    List<CardView> nodes = cardViewsInOrder(view);
    assertEquals(0, nodes.get(0).getTranslateX(), 1e-6);
    assertEquals(0, nodes.get(0).getTranslateY(), 1e-6);
    assertEquals(3, nodes.get(1).getTranslateX(), 1e-6);
    assertEquals(4, nodes.get(1).getTranslateY(), 1e-6);
    assertEquals(6, nodes.get(2).getTranslateX(), 1e-6);
    assertEquals(8, nodes.get(2).getTranslateY(), 1e-6);
  }

  private static Pile singleCardPile() {
    Pile pile = new Pile();
    pile.addToTop(sampleCards(1).getFirst(), true);
    return pile;
  }
}
