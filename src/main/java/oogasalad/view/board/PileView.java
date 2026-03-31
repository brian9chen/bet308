package oogasalad.view.board;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javafx.geometry.Pos;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import oogasalad.model.data.Card;
import oogasalad.model.data.Pile;
import oogasalad.view.card.CardView;

/**
 * Renders a Pile: each slot is a CardView with face taken from Pile.Entry. Bottom of the pile is
 * index 0; the top is the last index. Two layouts are supported: a stacked deck look with small x/y
 * offsets, or a horizontal row like community cards.
 *
 * @author Brian Chen
 */
public class PileView extends StackPane {

  /**
   * STACKED centers cards with incremental translate so deeper cards peek from behind. SPREAD lays
   * cards in one row, bottom index on the left and top on the right (same reading order as HandView).
   */
  public enum DisplayStyle {
    STACKED,
    SPREAD
  }

  private static final double DEFAULT_STACK_OFFSET_X = 2;
  private static final double DEFAULT_STACK_OFFSET_Y = 2;
  private static final double SPREAD_MIN_VISIBLE_STRIP_PIXELS = 4;
  private static final double DEFAULT_MAX_OVERLAP_PIXELS = 48;
  private static final double DEFAULT_OVERLAP_WIDTH_RATIO = 0.65;
  private static final double DEFAULT_CARD_FIT_WIDTH = 72;

  private final double cardFitWidth;
  private final double stackOffsetX;
  private final double stackOffsetY;
  private final double spreadOverlapPixels;

  private DisplayStyle displayStyle = DisplayStyle.STACKED;

  public PileView(
      double cardFitWidth,
      double stackOffsetX,
      double stackOffsetY,
      double spreadOverlapPixels) {
    this.cardFitWidth = cardFitWidth;
    this.stackOffsetX = stackOffsetX;
    this.stackOffsetY = stackOffsetY;
    this.spreadOverlapPixels = spreadOverlapPixels;
    getStyleClass().add("pile-view");
    setMinSize(0, 0);
  }

  public PileView(double cardFitWidth) {
    this(
        cardFitWidth,
        DEFAULT_STACK_OFFSET_X,
        DEFAULT_STACK_OFFSET_Y,
        Math.min(DEFAULT_MAX_OVERLAP_PIXELS, cardFitWidth * DEFAULT_OVERLAP_WIDTH_RATIO));
  }

  public PileView() {
    this(DEFAULT_CARD_FIT_WIDTH);
  }

  public DisplayStyle getDisplayStyle() {
    return displayStyle;
  }

  /**
   * Switches layout. Call setFromPile or setEntries again if the pile is already showing.
   *
   * @param displayStyle must not be null
   */
  public void setDisplayStyle(DisplayStyle displayStyle) {
    this.displayStyle = Objects.requireNonNull(displayStyle, "displayStyle");
  }

  /** Renders every slot in the pile in bottom-to-top order. */
  public void setFromPile(Pile pile) {
    Objects.requireNonNull(pile, "pile");
    setEntries(pile.asUnmodifiableList());
  }

  /**
   * Replaces the view from a bottom-to-top list of entries (index 0 is bottom).
   *
   * @param entries must not be null
   */
  public void setEntries(List<Pile.Entry> entries) {
    Objects.requireNonNull(entries, "entries");
    getChildren().clear();
    if (entries.isEmpty()) {
      return;
    }
    if (displayStyle == DisplayStyle.SPREAD) {
      getChildren().add(buildSpreadRow(entries));
      return;
    }
    for (int i = 0; i < entries.size(); i++) {
      Pile.Entry e = entries.get(i);
      CardView cv = new CardView(e.card(), cardFitWidth);
      cv.setFaceUp(e.faceUp());
      cv.setTranslateX(i * stackOffsetX);
      cv.setTranslateY(i * stackOffsetY);
      getChildren().add(cv);
    }
  }

  /**
   * Convenience when every slot is face-up; order is bottom to top.
   *
   * @param cardsBottomToTop must not be null; no element may be null
   */
  public void setCardsFaceUp(Iterable<Card> cardsBottomToTop) {
    Objects.requireNonNull(cardsBottomToTop, "cardsBottomToTop");
    List<Pile.Entry> entries = new ArrayList<>();
    for (Card c : cardsBottomToTop) {
      entries.add(new Pile.Entry(Objects.requireNonNull(c, "card"), true));
    }
    setEntries(entries);
  }

  private HBox buildSpreadRow(List<Pile.Entry> entries) {
    double maxOverlap = Math.max(0, cardFitWidth - SPREAD_MIN_VISIBLE_STRIP_PIXELS);
    double spacing = -Math.min(spreadOverlapPixels, maxOverlap);
    HBox row = new HBox(spacing);
    row.setAlignment(Pos.BOTTOM_CENTER);
    row.getStyleClass().add("pile-view-spread");
    for (Pile.Entry e : entries) {
      CardView cv = new CardView(e.card(), cardFitWidth);
      cv.setFaceUp(e.faceUp());
      row.getChildren().add(cv);
    }
    StackPane.setAlignment(row, Pos.CENTER);
    return row;
  }

  public void clearPile() {
    getChildren().clear();
  }

  public double getCardFitWidth() {
    return cardFitWidth;
  }

  public double getStackOffsetX() {
    return stackOffsetX;
  }

  public double getStackOffsetY() {
    return stackOffsetY;
  }
}
