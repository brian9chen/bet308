package oogasalad.view.card;

import java.util.Objects;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import oogasalad.model.data.Card;
import oogasalad.model.uno.UnoCardMapper;

/**
 * JavaFX node that shows a playing card using bundled standard-52 PNGs, or UNO art from
 * {@link UnoCardImagePaths} when the card carries {@link UnoCardMapper#ATTR_UNO_TYPE_ID}.
 *
 * @author Brian Chen
 */
public class CardView extends StackPane {

  private static final double DEFAULT_FIT_WIDTH = 72;
  private static final boolean DEFAULT_FACE_UP = true;

  private final ImageView imageView;
  private final Image backImage;
  private Image faceImage;
  private Card card;

  private final BooleanProperty faceUp = new SimpleBooleanProperty(this, "faceUp", DEFAULT_FACE_UP);

  /**
   * @param card     card to display when face-up; must not be null
   * @param fitWidth target width in pixels; height follows the image aspect ratio
   */
  public CardView(Card card, double fitWidth) {
    this.card = Objects.requireNonNull(card, "card");
    getStyleClass().add("card-view");

    backImage = loadBackImage(card);
    faceImage = loadFaceImage(card);

    imageView = new ImageView(faceImage);
    imageView.setPreserveRatio(true);
    imageView.setSmooth(true);
    imageView.setFitWidth(fitWidth);

    prefWidthProperty().bind(imageView.fitWidthProperty());
    prefHeightProperty().bind(imageView.fitHeightProperty());
    maxWidthProperty().bind(imageView.fitWidthProperty());
    maxHeightProperty().bind(imageView.fitHeightProperty());

    getChildren().add(imageView);

    faceUp.addListener((obs, was, isUp) -> imageView.setImage(Boolean.TRUE.equals(isUp) ? faceImage : backImage));
  }

  /**
   * Same as the two-argument constructor with the default fit width.
   */
  public CardView(Card card) {
    this(card, DEFAULT_FIT_WIDTH);
  }

  private static Image loadFaceImage(Card card) {
    if (card.hasAttribute(UnoCardMapper.ATTR_UNO_TYPE_ID)) {
      Image uno = loadRequired(UnoCardImagePaths.faceImagePathFor(card));
      if (uno != null) {
        return uno;
      }
    }
    return loadRequired(Standard52CardImagePaths.faceImagePathFor(card));
  }

  private static Image loadBackImage(Card card) {
    if (card.hasAttribute(UnoCardMapper.ATTR_UNO_TYPE_ID)) {
      Image unoBack = loadRequired(UnoCardImagePaths.faceDownImagePath());
      if (unoBack != null) {
        return unoBack;
      }
    }
    return loadRequired(Standard52CardImagePaths.faceDownImagePath());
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
    faceImage = loadFaceImage(newCard);
    if (faceUp.get()) {
      imageView.setImage(faceImage);
    }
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
