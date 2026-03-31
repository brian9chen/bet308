package oogasalad.view.board;

import java.util.Objects;
import javafx.geometry.Pos;
import javafx.scene.layout.HBox;
import oogasalad.model.data.Card;
import oogasalad.view.card.CardView;

/**
 * Horizontal fan of cards in deal order: index 0 and iterator order are leftmost, newest cards toward
 * the right. Uses overlapping CardView nodes so a full hand stays compact.
 *
 * @author Brian Chen
 */
public class HandView extends HBox {

  private static final double SPREAD_MIN_VISIBLE_STRIP_PIXELS = 4;
  private static final double DEFAULT_MAX_OVERLAP_PIXELS = 48;
  private static final double DEFAULT_OVERLAP_WIDTH_RATIO = 0.65;
  private static final double DEFAULT_CARD_FIT_WIDTH = 72;

  private final double cardFitWidth;
  private final double overlapPixels;

  /**
   * @param cardFitWidth  width passed to each CardView
   * @param overlapPixels how far each card overlaps the previous; capped so spacing never exceeds
   *                      roughly one card width
   */
  public HandView(double cardFitWidth, double overlapPixels) {
    this.cardFitWidth = cardFitWidth;
    this.overlapPixels = overlapPixels;
    setAlignment(Pos.BOTTOM_CENTER);
    getStyleClass().add("hand-view");
    double maxOverlap = Math.max(0, cardFitWidth - SPREAD_MIN_VISIBLE_STRIP_PIXELS);
    setSpacing(-Math.min(overlapPixels, maxOverlap));
  }

  /**
   * Same as the two-argument constructor with overlap chosen from the card width.
   *
   * @param cardFitWidth width passed to each CardView
   */
  public HandView(double cardFitWidth) {
    this(
        cardFitWidth,
        Math.min(DEFAULT_MAX_OVERLAP_PIXELS, cardFitWidth * DEFAULT_OVERLAP_WIDTH_RATIO));
  }

  /** Default card width. */
  public HandView() {
    this(DEFAULT_CARD_FIT_WIDTH);
  }

  /**
   * Replaces all nodes from the given sequence. Each card is face-up until you call setCardFaceUp.
   *
   * @param cards must not be null; iteration order is preserved
   */
  public void setCards(Iterable<Card> cards) {
    Objects.requireNonNull(cards, "cards");
    getChildren().clear();
    for (Card card : cards) {
      getChildren().add(new CardView(card, cardFitWidth));
    }
  }

  /**
   * Changes whether a single slot shows face or back. Indices match setCards / hand order.
   *
   * @param index   slot index from 0 through size minus one
   * @param faceUp  true for face, false for back
   */
  public void setCardFaceUp(int index, boolean faceUp) {
    var node = getChildren().get(index);
    if (!(node instanceof CardView cardView)) {
      throw new IllegalStateException("expected CardView at index " + index);
    }
    cardView.setFaceUp(faceUp);
  }

  /** Removes every card node. */
  public void clearCards() {
    getChildren().clear();
  }

  public double getCardFitWidth() {
    return cardFitWidth;
  }

  public double getOverlapPixels() {
    return overlapPixels;
  }
}
