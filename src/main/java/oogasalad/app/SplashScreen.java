package oogasalad.app;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;

/**
 * Startup screen: background art (CSS), default games in a grid, and entry to the authoring flow.
 */
public class SplashScreen {

  private static final String ENGLISH_BUNDLE = "i18n.English";
  private static final String SPANISH_BUNDLE = "i18n.Spanish";

  private static final double ROOT_SPACING = 16;
  /** Extra inset so the game grid sits below header artwork. */
  private static final double CENTER_TOP_INSET = 72;
  private static final double GRID_GAP = 24;
  private static final double TILE_MIN_WIDTH = 280;
  private static final double TILE_MIN_HEIGHT = 160;

  private final ResourceBundle uiText;

  public SplashScreen(ResourceBundle uiText) {
    this.uiText = Objects.requireNonNull(uiText, "uiText");
  }

  /**
   * @param onGameSelected              receives normalized path to game JSON when a play tile is chosen
   * @param onLanguageBundleChanged     receives base bundle name when language changes
   * @param transitionToAuthoringHandler opens the authoring entry screen (implementation supplied by
   *                                    app shell)
   * @param defaultPlayableGames        built-in tiles from {@link GameFileProvider#getDefaultPlayableGames()}
   */
  public Scene buildScene(
      Consumer<String> onGameSelected,
      Consumer<String> onLanguageBundleChanged,
      Runnable transitionToAuthoringHandler,
      List<GameFileProvider.PlayableDefault> defaultPlayableGames,
      double requestedWidth,
      double requestedHeight
  ) {
    Objects.requireNonNull(onGameSelected, "onGameSelected");
    Objects.requireNonNull(onLanguageBundleChanged, "onLanguageBundleChanged");
    Objects.requireNonNull(transitionToAuthoringHandler, "transitionToAuthoringHandler");
    Objects.requireNonNull(defaultPlayableGames, "defaultPlayableGames");

    Label subtitle = createSubtitleLabel();
    Label languageLabel = createLanguageLabel();
    ComboBox<LanguageOption> languageSelector = createLanguageSelector();

    List<Button> gameTileButtons = new ArrayList<>();
    GridPane grid = new GridPane();
    grid.setHgap(GRID_GAP);
    grid.setVgap(GRID_GAP);
    grid.setPadding(Insets.EMPTY);
    grid.getStyleClass().add("splash-game-grid");
    grid.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

    ColumnConstraints leftCol = new ColumnConstraints();
    leftCol.setPercentWidth(50);
    ColumnConstraints rightCol = new ColumnConstraints();
    rightCol.setPercentWidth(50);
    grid.getColumnConstraints().addAll(leftCol, rightCol);

    RowConstraints topRow = new RowConstraints();
    topRow.setPercentHeight(50);
    topRow.setVgrow(Priority.ALWAYS);
    RowConstraints bottomRow = new RowConstraints();
    bottomRow.setPercentHeight(50);
    bottomRow.setVgrow(Priority.ALWAYS);
    grid.getRowConstraints().addAll(topRow, bottomRow);

    int colIndex = 0;
    int rowIndex = 0;
    for (GameFileProvider.PlayableDefault game : defaultPlayableGames) {
      Button tile = createGameTile(game, onGameSelected);
      gameTileButtons.add(tile);
      grid.add(tile, colIndex, rowIndex);
      colIndex++;
      if (colIndex > 1) {
        colIndex = 0;
        rowIndex++;
      }
    }

    Button authoringTile = new Button(uiText.getString("splash.tile.authoring"));
    authoringTile.getStyleClass().addAll("splash-game-tile", "splash-game-tile-authoring");
    authoringTile.setMinSize(TILE_MIN_WIDTH, TILE_MIN_HEIGHT);
    authoringTile.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
    authoringTile.setOnAction(e -> transitionToAuthoringHandler.run());
    grid.add(authoringTile, colIndex, rowIndex);
    GridPane.setHgrow(authoringTile, Priority.ALWAYS);
    GridPane.setVgrow(authoringTile, Priority.ALWAYS);
    GridPane.setFillWidth(authoringTile, true);
    GridPane.setFillHeight(authoringTile, true);

    for (Button b : gameTileButtons) {
      GridPane.setHgrow(b, Priority.ALWAYS);
      GridPane.setVgrow(b, Priority.ALWAYS);
      GridPane.setFillWidth(b, true);
      GridPane.setFillHeight(b, true);
      b.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
    }

    HBox topBar = new HBox(ROOT_SPACING, languageLabel, languageSelector);
    topBar.setAlignment(Pos.CENTER_LEFT);
    topBar.setPadding(new Insets(16, 32, 8, 32));
    topBar.getStyleClass().add("splash-language-bar");

    VBox center = new VBox(ROOT_SPACING, subtitle, grid);
    center.setAlignment(Pos.TOP_CENTER);
    center.setPadding(new Insets(CENTER_TOP_INSET, 48, 48, 48));
    center.getStyleClass().add("splash-center");
    center.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
    VBox.setVgrow(grid, Priority.ALWAYS);

    BorderPane root = new BorderPane();
    root.setTop(topBar);
    root.setCenter(center);
    root.getStyleClass().add("splash-screen");
    root.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

    attachLanguageChangeHandler(
        languageSelector,
        subtitle,
        languageLabel,
        gameTileButtons,
        defaultPlayableGames,
        authoringTile,
        onLanguageBundleChanged);

    return new Scene(root, requestedWidth, requestedHeight);
  }

  private Button createGameTile(
      GameFileProvider.PlayableDefault game,
      Consumer<String> onGameSelected) {
    Button tile = new Button(uiText.getString(game.resourceLabelKey()));
    tile.getStyleClass().add("splash-game-tile");
    tile.setMinSize(TILE_MIN_WIDTH, TILE_MIN_HEIGHT);
    tile.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
    tile.setOnAction(e -> {
      if (!Files.isRegularFile(game.definitionPath())) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(uiText.getString("splash.missingGameTitle"));
        alert.setHeaderText(null);
        alert.setContentText(
            uiText.getString("splash.missingGameMessage") + "\n" + game.pathStringNormalized());
        alert.showAndWait();
        return;
      }
      onGameSelected.accept(game.pathStringNormalized());
    });
    return tile;
  }

  private Label createSubtitleLabel() {
    Label subtitle = new Label(uiText.getString("splash.subtitle"));
    subtitle.getStyleClass().add("splash-subtitle");
    return subtitle;
  }

  private Label createLanguageLabel() {
    Label languageLabel = new Label(uiText.getString("splash.languageLabel"));
    languageLabel.getStyleClass().add("splash-subtitle");
    return languageLabel;
  }

  private ComboBox<LanguageOption> createLanguageSelector() {
    ComboBox<LanguageOption> languageSelector = new ComboBox<>();
    languageSelector.getStyleClass().add("language-selector");
    refreshLanguageOptions(languageSelector, uiText);
    return languageSelector;
  }

  private void attachLanguageChangeHandler(
      ComboBox<LanguageOption> languageSelector,
      Label subtitle,
      Label languageLabel,
      List<Button> gameTileButtons,
      List<GameFileProvider.PlayableDefault> defaultPlayableGames,
      Button authoringTileButton,
      Consumer<String> onLanguageBundleChanged) {
    languageSelector.setOnAction(event -> {
      LanguageOption selected = languageSelector.getValue();
      if (selected == null) {
        return;
      }
      ResourceBundle selectedBundle = ResourceBundle.getBundle(selected.bundleName());
      subtitle.setText(selectedBundle.getString("splash.subtitle"));
      languageLabel.setText(selectedBundle.getString("splash.languageLabel"));
      for (int i = 0; i < gameTileButtons.size() && i < defaultPlayableGames.size(); i++) {
        gameTileButtons.get(i).setText(
            selectedBundle.getString(defaultPlayableGames.get(i).resourceLabelKey()));
      }
      authoringTileButton.setText(selectedBundle.getString("splash.tile.authoring"));
      refreshLanguageOptions(languageSelector, selectedBundle);
      onLanguageBundleChanged.accept(selected.bundleName());
    });
  }

  private void refreshLanguageOptions(
      ComboBox<LanguageOption> languageSelector, ResourceBundle bundle
  ) {
    LanguageOption english = new LanguageOption(
        ENGLISH_BUNDLE, bundle.getString("language.option.english")
    );
    LanguageOption spanish = new LanguageOption(
        SPANISH_BUNDLE, bundle.getString("language.option.spanish")
    );
    String selectedBundle = selectedBundleName(languageSelector);
    languageSelector.getItems().setAll(english, spanish);
    if (SPANISH_BUNDLE.equals(selectedBundle)) {
      languageSelector.setValue(spanish);
    } else {
      languageSelector.setValue(english);
    }
  }

  private String selectedBundleName(ComboBox<LanguageOption> languageSelector) {
    LanguageOption selected = languageSelector.getValue();
    if (selected == null) {
      return uiText.getBaseBundleName();
    }
    return selected.bundleName();
  }

  private record LanguageOption(String bundleName, String displayText) {
    @Override
    public String toString() {
      return displayText;
    }
  }
}
