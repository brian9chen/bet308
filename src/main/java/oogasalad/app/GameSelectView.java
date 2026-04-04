package oogasalad.app;

import java.util.List;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import oogasalad.app.GameSelectController.GameInfo;

/**
 * Grid-based game selection screen. Each game appears as a clickable tile showing its name,
 * description, and player range. Unavailable games are rendered with a "Coming Soon" overlay.
 *
 * @author Allen Yao
 * @author Brian Chen
 * @author Michael Setji
 */
public class GameSelectView {

  private final ResourceBundle uiText;
  private final List<GameInfo> games;

  /**
   * Creates the game selection view.
   *
   * @param uiText resource bundle for visible text
   * @param games  list of game metadata to display as tiles
   */
  public GameSelectView(ResourceBundle uiText, List<GameInfo> games) {
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.games = Objects.requireNonNull(games, "games");
  }

  /**
   * Builds and returns the game selection scene.
   *
   * @param onGameSelected callback receiving the selected game type string (e.g. "blackjack")
   * @param onBack         callback invoked when the user clicks the Back button
   * @param width          target scene width
   * @param height         target scene height
   * @return game selection scene
   */
  public Scene buildScene(
      Consumer<String> onGameSelected, Runnable onBack, double width, double height
  ) {
    Objects.requireNonNull(onGameSelected, "onGameSelected");
    Objects.requireNonNull(onBack, "onBack");

    Label title = new Label(resolveString("gameselect.title", "Choose Your Game"));
    title.getStyleClass().add("game-select-title");

    Label subtitle = new Label(
        resolveString("gameselect.subtitle", "Select a game from the collection below"));
    subtitle.getStyleClass().add("game-select-subtitle");

    FlowPane grid = new FlowPane();
    grid.setAlignment(Pos.CENTER);
    grid.getStyleClass().add("game-grid");

    for (GameInfo game : games) {
      grid.getChildren().add(buildTile(game, onGameSelected));
    }

    Button backButton = new Button(resolveString("gameselect.back", "\u2190 Back"));
    backButton.getStyleClass().addAll("action-btn", "back-btn");
    backButton.setOnAction(event -> onBack.run());

    VBox root = new VBox(title, subtitle, grid, backButton);
    root.setAlignment(Pos.CENTER);
    root.getStyleClass().add("game-select-screen");

    return new Scene(root, width, height);
  }

  private StackPane buildTile(GameInfo game, Consumer<String> onGameSelected) {
    Label nameLabel = new Label(game.displayName());
    nameLabel.getStyleClass().add("game-tile-name");

    Label descLabel = new Label(game.description());
    descLabel.getStyleClass().add("game-tile-desc");
    descLabel.setWrapText(true);

    String playersText = resolveString("gameselect.players", "Players") + ": "
        + game.minPlayers() + "-" + game.maxPlayers();
    Label playersLabel = new Label(playersText);
    playersLabel.getStyleClass().add("game-tile-players");

    VBox content = new VBox(nameLabel, descLabel, playersLabel);
    content.getStyleClass().add("game-tile-content");

    StackPane tile = new StackPane(content);
    tile.getStyleClass().add("game-tile");

    if (game.available()) {
      tile.setOnMouseClicked(event -> onGameSelected.accept(game.gameType()));
    } else {
      Label comingSoon = new Label(resolveString("gameselect.comingSoon", "Coming Soon"));
      comingSoon.getStyleClass().add("game-tile-coming-soon");
      tile.getChildren().add(comingSoon);
      tile.getStyleClass().add("game-tile-disabled");
    }

    return tile;
  }

  private String resolveString(String key, String fallback) {
    return uiText.containsKey(key) ? uiText.getString(key) : fallback;
  }
}
