package oogasalad.app.poker;

import java.util.Objects;
import java.util.ResourceBundle;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Intermediate screen shown after the player selects Texas Hold'em. Offers a choice between
 * single-player (vs AI) and multiplayer modes. Multiplayer is visually present but disabled
 * until implemented.
 *
 * @author Brian Chen
 */
public class PokerModeSelectView {

  private final ResourceBundle uiText;

  public PokerModeSelectView(ResourceBundle uiText) {
    this.uiText = Objects.requireNonNull(uiText, "uiText");
  }

  /**
   * Builds the mode selection scene.
   *
   * @param onSinglePlayer called when the player picks single-player
   * @param onBack         called when the player clicks Back
   * @param width          scene width
   * @param height         scene height
   * @return constructed scene
   */
  public Scene buildScene(Runnable onSinglePlayer, Runnable onBack, double width, double height) {
    Objects.requireNonNull(onSinglePlayer, "onSinglePlayer");
    Objects.requireNonNull(onBack, "onBack");

    Label title = new Label(resolve("poker.mode.title", "Texas Hold'em"));
    title.getStyleClass().add("game-select-title");

    Label subtitle = new Label(resolve("poker.mode.subtitle", "Choose your game mode"));
    subtitle.getStyleClass().add("game-select-subtitle");

    StackPane singleTile = buildModeTile(
        resolve("poker.mode.singleplayer", "Single Player"),
        resolve("poker.mode.singleplayerDesc", "Play against AI opponents"),
        true, onSinglePlayer);

    StackPane multiTile = buildModeTile(
        resolve("poker.mode.multiplayer", "Multiplayer"),
        resolve("poker.mode.multiplayerDesc", "Play against other players online"),
        false, null);

    HBox tileRow = new HBox(32, singleTile, multiTile);
    tileRow.setAlignment(Pos.CENTER);

    Button backButton = new Button(resolve("gameselect.back", "\u2190 Back"));
    backButton.getStyleClass().addAll("action-btn", "back-btn");
    backButton.setOnAction(e -> onBack.run());

    VBox root = new VBox(18, title, subtitle, tileRow, backButton);
    root.setAlignment(Pos.CENTER);
    root.getStyleClass().add("poker-mode-select");

    return new Scene(root, width, height);
  }

  private StackPane buildModeTile(
      String name, String description, boolean enabled, Runnable onClick) {
    Label nameLabel = new Label(name);
    nameLabel.getStyleClass().add("game-tile-name");

    Label descLabel = new Label(description);
    descLabel.getStyleClass().add("game-tile-desc");
    descLabel.setWrapText(true);

    VBox content = new VBox(10, nameLabel, descLabel);
    content.getStyleClass().add("game-tile-content");

    StackPane tile = new StackPane(content);
    tile.getStyleClass().add("game-tile");
    tile.getStyleClass().add("mode-tile");

    if (enabled && onClick != null) {
      tile.setOnMouseClicked(e -> onClick.run());
    } else {
      Label comingSoon = new Label(resolve("poker.mode.comingSoon", "Coming Soon"));
      comingSoon.getStyleClass().add("game-tile-coming-soon");
      tile.getChildren().add(comingSoon);
      tile.getStyleClass().add("game-tile-disabled");
    }

    return tile;
  }

  private String resolve(String key, String fallback) {
    return uiText.containsKey(key) ? uiText.getString(key) : fallback;
  }
}
