package oogasalad.view.card;

import java.util.Map;
import java.util.Objects;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import oogasalad.model.data.Card;
import oogasalad.view.ViewConstants;

/**
 * JavaFX node that shows a playing card using bundled standard-52 PNGs, UNO JPEGs when suit/rank match
 * {@link StandardUnoCardImagePaths}, or a text fallback when no asset exists; face-down uses UNO back
 * art for UNO cards and standard-52 back art otherwise.
 *
 * @author Brian Chen
 * @author Lydia Jung
 */
public class CardView extends StackPane {

  private static final boolean DEFAULT_FACE_UP = true;
  private static final int TEXT_CARD_CORNER_RADIUS = 8;
  private static final int TEXT_VBOX_SPACING = 4;
  private static final int TEXT_CARD_BORDER_W = 2;
  private static final double RANK_LABEL_WIDTH_FRACTION = 0.28;
  private static final double SUIT_LABEL_WIDTH_FRACTION = 0.16;

  private static final Map<String, String> SUIT_COLORS = Map.of(
      "red", "#dc3545", "blue", "#0d6efd", "green", "#198754",
      "yellow", "#ffc107", "wild", "#343a40",
      "hearts", "#dc3545", "diamonds", "#dc3545",
      "clubs", "#2d2d2d", "spades", "#2d2d2d"
  );

  private final ImageView imageView;
  private Image backImage;
  private final double fitWidth;
  private Image faceImage;
  private Node faceNode;
  private Card card;

  private final BooleanProperty faceUp = new SimpleBooleanProperty(this, "faceUp", DEFAULT_FACE_UP);

  /**
   * @param card     card to display when face-up; must not be null
   * @param fitWidth target width in pixels; height follows the image aspect ratio
   */
  public CardView(Card card, double fitWidth) {
    this.card = Objects.requireNonNull(card, "card");
    this.fitWidth = fitWidth;
    getStyleClass().add("card-view");

    backImage = loadRequired(resolveBackClasspathPath(card));
    faceImage = loadRequired(resolveFaceClasspathPath(card));

    imageView = new ImageView(backImage);
    imageView.setPreserveRatio(true);
    imageView.setSmooth(true);
    imageView.setFitWidth(fitWidth);

    if (faceImage != null) {
      faceNode = null;
      imageView.setImage(faceImage);
    } else {
      faceNode = buildTextCard(card, fitWidth);
    }

    prefWidthProperty().bind(imageView.fitWidthProperty());
    maxWidthProperty().bind(imageView.fitWidthProperty());

    getChildren().add(faceNode != null ? faceNode : imageView);

    faceUp.addListener((obs, was, isUp) -> {
      getChildren().clear();
      if (Boolean.TRUE.equals(isUp)) {
        if (faceImage != null) {
          imageView.setImage(faceImage);
          getChildren().add(imageView);
        } else if (faceNode != null) {
          getChildren().add(faceNode);
        } else {
          imageView.setImage(backImage);
          getChildren().add(imageView);
        }
      } else {
        imageView.setImage(backImage);
        getChildren().add(imageView);
      }
    });
  }

  /**
   * Same as the two-argument constructor with the default fit width.
   */
  public CardView(Card card) {
    this(card, ViewConstants.CARD_WIDTH);
  }

  private static String resolveFaceClasspathPath(Card c) {
    String uno = StandardUnoCardImagePaths.faceImagePathIfApplicable(c);
    if (uno != null && CardView.class.getResource(uno) != null) {
      return uno;
    }
    return Standard52CardImagePaths.faceImagePathFor(c);
  }

  private static String resolveBackClasspathPath(Card c) {
    if (StandardUnoCardImagePaths.isUnoCard(c)
        && CardView.class.getResource(StandardUnoCardImagePaths.faceDownImagePath()) != null) {
      return StandardUnoCardImagePaths.faceDownImagePath();
    }
    return Standard52CardImagePaths.faceDownImagePath();
  }

  private static Image loadRequired(String classpathPath) {
    var url = CardView.class.getResource(classpathPath);
    if (url == null) {
      return null; // NOTE: removed exception for testing, so UI update is not interrupted by this exception
      // throw new IllegalStateException("Missing classpath image: " + classpathPath); // NOTE: should be added back once card images are available
    }
    return new Image(url.toExternalForm());
  }

  public Card getCard() {
    return card;
  }

  /**
   * Rebinds face art to a new card so the same node can be recycled in a hand UI.
   *
   * @param newCard must not be null
   */
  public void setCard(Card newCard) {
    this.card = Objects.requireNonNull(newCard, "newCard");
    backImage = loadRequired(resolveBackClasspathPath(newCard));
    faceImage = loadRequired(resolveFaceClasspathPath(newCard));
    if (faceImage != null) {
      faceNode = null;
    } else {
      faceNode = buildTextCard(newCard, fitWidth);
    }
    if (faceUp.get()) {
      getChildren().clear();
      if (faceImage != null) {
        imageView.setImage(faceImage);
        getChildren().add(imageView);
      } else if (faceNode != null) {
        getChildren().add(faceNode);
      } else {
        imageView.setImage(backImage);
        getChildren().add(imageView);
      }
    } else {
      imageView.setImage(backImage);
      getChildren().clear();
      getChildren().add(imageView);
    }
  }

  private static Node buildTextCard(Card card, double width) {
    double height = width * ViewConstants.CARD_ASPECT_RATIO;
    String suit = card.getSuit();
    String rank = card.getRank();
    String bgColor = SUIT_COLORS.getOrDefault(suit.toLowerCase(), "#6c757d");
    boolean lightText = !suit.equalsIgnoreCase("yellow");

    Label rankLabel = new Label(rank);
    rankLabel.setStyle(String.format(
        "-fx-font-size: %.0fpx; -fx-font-weight: bold; -fx-text-fill: %s;",
        width * RANK_LABEL_WIDTH_FRACTION, lightText ? "white" : "#222"));

    Label suitLabel = new Label(suit);
    suitLabel.setStyle(String.format(
        "-fx-font-size: %.0fpx; -fx-text-fill: %s;",
        width * SUIT_LABEL_WIDTH_FRACTION, lightText ? "rgba(255,255,255,0.85)" : "rgba(0,0,0,0.7)"));

    VBox box = new VBox(TEXT_VBOX_SPACING, rankLabel, suitLabel);
    box.setAlignment(Pos.CENTER);
    box.setPrefSize(width, height);
    box.setMinSize(width, height);
    box.setMaxSize(width, height);
    box.setStyle(String.format(
        "-fx-background-color: %s; -fx-background-radius: %d; "
        + "-fx-border-color: rgba(255,255,255,0.3); -fx-border-radius: %2$d; -fx-border-width: %3$d;",
        bgColor, TEXT_CARD_CORNER_RADIUS, TEXT_CARD_CORNER_RADIUS, TEXT_CARD_BORDER_W));

    return box;
  }

  public boolean isFaceUp() {
    return faceUp.get();
  }

  public void setFaceUp(boolean value) {
    faceUp.set(value);
  }

  public BooleanProperty faceUpProperty() {
    return faceUp;
  }

  public ImageView getImageView() {
    return imageView;
  }
}
