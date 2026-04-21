package oogasalad.app;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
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
import javafx.scene.layout.VBox;

/**
 * Startup screen: background art (CSS), default games in a grid, and entry to the authoring flow.
 * 
 * @author Michael Setji
 */
public class SplashScreen {

  /**
   * Optional account strip: signed-in users see cloud saves and chip balance; guests see a path
   * back to the auth gate.
   */
  public record SplashAccountBar(
      AccountSession account,
      Runnable onOpenCloudSaves,
      Runnable onSignIn,
      Runnable onLogout) {
  }

  private static final String ENGLISH_BUNDLE = "i18n.English";
  private static final String SPANISH_BUNDLE = "i18n.Spanish";

  private static final double ROOT_SPACING = 16;
  /** Horizontal padding for the bottom grid strip (left / right). */
  private static final double SPLASH_GRID_SIDE_INSET = 48;
  /**
   * Space between the bottom of the window and the game grid. Increase to lift the grid off
   * the lower edge; decrease to tuck it closer to the bottom.
   */
  private static final double SPLASH_GRID_BOTTOM_INSET = 40;
  private static final double GRID_GAP = 20;
  private static final double TILE_MIN_WIDTH = 280;
  /**
   * Tile height (splash buttons). Tune here in code, or mirror in {@code game.css} under
   * {@code .splash-game-tile} ({@code -fx-min-height}, {@code -fx-pref-height}, {@code -fx-max-height}).
   */
  private static final double TILE_PREF_HEIGHT = 92;
  private static final double TILE_MIN_HEIGHT = 88;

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
   * @param dataGamesRelativeToGamesRoot  relative paths under {@link GameFileProvider#GAMES_ROOT} from
   *                                    {@link GameFileProvider#findAllAvailableGameConfigurations(Path)};
   *                                    may be empty
   */
  public Scene buildScene(
      Consumer<String> onGameSelected,
      Consumer<String> onLanguageBundleChanged,
      Runnable transitionToAuthoringHandler,
      List<GameFileProvider.PlayableDefault> defaultPlayableGames,
      List<String> dataGamesRelativeToGamesRoot,
      double requestedWidth,
      double requestedHeight
  ) {
    return buildScene(
        onGameSelected,
        onLanguageBundleChanged,
        transitionToAuthoringHandler,
        defaultPlayableGames,
        dataGamesRelativeToGamesRoot,
        null,
        null,
        null,
        requestedWidth,
        requestedHeight);
  }

  /**
   * @param accountBar when non-null, shows a strip with cloud-save entry / guest sign-in (caller
   *                   wires server-backed actions).
   * @param onDataGameLoadedIntoAuthoring when non-null, adds a second "open in authoring" button
   *                                      next to the data-games Play button.
   * @param onNetworkPoker when non-null, adds a splash control to open networked heads-up poker.
   */
  public Scene buildScene(
      Consumer<String> onGameSelected,
      Consumer<String> onLanguageBundleChanged,
      Runnable transitionToAuthoringHandler,
      List<GameFileProvider.PlayableDefault> defaultPlayableGames,
      List<String> dataGamesRelativeToGamesRoot,
      SplashAccountBar accountBar,
      Consumer<String> onDataGameLoadedIntoAuthoring,
      Runnable onNetworkPoker,
      double requestedWidth,
      double requestedHeight
  ) {
    Objects.requireNonNull(onGameSelected, "onGameSelected");
    Objects.requireNonNull(onLanguageBundleChanged, "onLanguageBundleChanged");
    Objects.requireNonNull(transitionToAuthoringHandler, "transitionToAuthoringHandler");
    Objects.requireNonNull(defaultPlayableGames, "defaultPlayableGames");
    Objects.requireNonNull(dataGamesRelativeToGamesRoot, "dataGamesRelativeToGamesRoot");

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
    authoringTile.setPrefHeight(TILE_PREF_HEIGHT);
    authoringTile.setMaxHeight(TILE_PREF_HEIGHT);
    authoringTile.setMaxWidth(Double.MAX_VALUE);
    authoringTile.setOnAction(e -> transitionToAuthoringHandler.run());
    grid.add(authoringTile, colIndex, rowIndex);
    GridPane.setHgrow(authoringTile, Priority.ALWAYS);
    GridPane.setVgrow(authoringTile, Priority.NEVER);
    GridPane.setFillWidth(authoringTile, true);
    GridPane.setFillHeight(authoringTile, false);
    GridPane.setValignment(authoringTile, VPos.TOP);

    for (Button b : gameTileButtons) {
      GridPane.setHgrow(b, Priority.ALWAYS);
      GridPane.setVgrow(b, Priority.NEVER);
      GridPane.setFillWidth(b, true);
      GridPane.setFillHeight(b, false);
      GridPane.setValignment(b, VPos.TOP);
      b.setPrefHeight(TILE_PREF_HEIGHT);
      b.setMaxHeight(TILE_PREF_HEIGHT);
      b.setMaxWidth(Double.MAX_VALUE);
    }

    HBox topBar = new HBox(ROOT_SPACING, languageLabel, languageSelector);
    topBar.setAlignment(Pos.CENTER_LEFT);
    topBar.setPadding(new Insets(16, 32, 8, 32));
    topBar.getStyleClass().add("splash-language-bar");

    VBox topStack = new VBox(8);
    AccountBarRefs accountRefs = null;
    if (accountBar != null) {
      HBox accountRow = new HBox(12);
      accountRow.setAlignment(Pos.CENTER_LEFT);
      accountRow.setPadding(new Insets(12, 32, 0, 32));
      accountRow.getStyleClass().add("splash-account-bar");
      if (accountBar.account().isGuest()) {
        Label guest = new Label(uiText.getString("splash.guestMode"));
        guest.setWrapText(true);
        Button signIn = new Button(uiText.getString("splash.signIn"));
        signIn.getStyleClass().addAll("action-btn", "btn-active");
        signIn.setOnAction(e -> accountBar.onSignIn().run());
        accountRow.getChildren().addAll(guest, signIn);
        accountRefs = new AccountBarRefs(guest, signIn, null, null, null, null,
            accountBar.account().chipBalance());
      } else {
        Label email = new Label(accountBar.account().email());
        Label chips = new Label(
            uiText.getString("splash.chipsPrefix") + ": " + accountBar.account().chipBalance());
        Button cloud = new Button(uiText.getString("splash.cloudSaves"));
        cloud.getStyleClass().addAll("action-btn", "btn-active");
        cloud.setOnAction(e -> accountBar.onOpenCloudSaves().run());
        Button logout = new Button(uiText.getString("splash.logout"));
        logout.setOnAction(e -> accountBar.onLogout().run());
        accountRow.getChildren().addAll(email, chips, cloud, logout);
        accountRefs = new AccountBarRefs(null, null, email, chips, cloud, logout,
            accountBar.account().chipBalance());
      }
      topStack.getChildren().add(accountRow);
    }
    topStack.getChildren().add(topBar);

    Label dataGamesLabel = new Label(uiText.getString("splash.dataGamesLabel"));
    dataGamesLabel.getStyleClass().add("splash-subtitle");

    ComboBox<String> dataGamePicker = new ComboBox<>();
    dataGamePicker.getStyleClass().add("language-selector");
    dataGamePicker.setPromptText(uiText.getString("splash.dataGamesPrompt"));
    dataGamePicker.getItems().setAll(dataGamesRelativeToGamesRoot);
    dataGamePicker.setPrefWidth(420);
    dataGamePicker.setMaxWidth(520);
    HBox.setHgrow(dataGamePicker, Priority.NEVER);
    dataGamePicker.setDisable(dataGamesRelativeToGamesRoot.isEmpty());

    Button playDataGameButton = new Button(uiText.getString("splash.dataGamesPlayButton"));
    playDataGameButton.getStyleClass().addAll("action-btn", "btn-active");
    playDataGameButton.setDisable(dataGamesRelativeToGamesRoot.isEmpty());
    playDataGameButton.setOnAction(e -> {
      String relative = dataGamePicker.getValue();
      if (relative == null || relative.isBlank()) {
        return;
      }
      Path resolved = GameFileProvider.resolveRelativeToGamesRoot(relative);
      String normalized = resolved.toString().replace('\\', '/');
      if (!Files.isRegularFile(resolved)) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(uiText.getString("splash.missingGameTitle"));
        alert.setHeaderText(null);
        alert.setContentText(
            uiText.getString("splash.missingGameMessage") + "\n" + normalized);
        alert.showAndWait();
        return;
      }
      onGameSelected.accept(normalized);
    });

    Button loadAuthoringButton = null;
    if (onDataGameLoadedIntoAuthoring != null) {
      loadAuthoringButton = new Button(uiText.getString("splash.dataGamesLoadAuthoringButton"));
      loadAuthoringButton.getStyleClass().add("action-btn");
      loadAuthoringButton.setDisable(dataGamesRelativeToGamesRoot.isEmpty());
      Button buttonRef = loadAuthoringButton;
      loadAuthoringButton.setOnAction(e -> {
        String relative = dataGamePicker.getValue();
        if (relative == null || relative.isBlank()) {
          return;
        }
        Path resolved = GameFileProvider.resolveRelativeToGamesRoot(relative);
        String normalized = resolved.toString().replace('\\', '/');
        if (!Files.isRegularFile(resolved)) {
          Alert alert = new Alert(Alert.AlertType.ERROR);
          alert.setTitle(uiText.getString("splash.missingGameTitle"));
          alert.setHeaderText(null);
          alert.setContentText(
              uiText.getString("splash.missingGameMessage") + "\n" + normalized);
          alert.showAndWait();
          return;
        }
        onDataGameLoadedIntoAuthoring.accept(normalized);
      });
    }

    HBox dataGamesRow = new HBox(ROOT_SPACING, dataGamesLabel, dataGamePicker, playDataGameButton);
    if (loadAuthoringButton != null) {
      dataGamesRow.getChildren().add(loadAuthoringButton);
    }
    dataGamesRow.setAlignment(Pos.CENTER);
    dataGamesRow.getStyleClass().add("splash-data-games-row");

    Button networkPokerButton = null;
    VBox bottomStack = new VBox(GRID_GAP);
    bottomStack.setAlignment(Pos.CENTER);
    bottomStack.setMaxWidth(Double.MAX_VALUE);
    bottomStack.getChildren().add(dataGamesRow);
    if (onNetworkPoker != null) {
      networkPokerButton = new Button(uiText.getString("splash.networkPoker"));
      networkPokerButton.getStyleClass().addAll("action-btn", "btn-active");
      networkPokerButton.setMaxWidth(Double.MAX_VALUE);
      networkPokerButton.setOnAction(e -> onNetworkPoker.run());
      bottomStack.getChildren().add(networkPokerButton);
    }
    bottomStack.getChildren().add(grid);

    HBox bottomBar = new HBox(bottomStack);
    bottomBar.setAlignment(Pos.CENTER);
    bottomBar.setPadding(
        new Insets(16, SPLASH_GRID_SIDE_INSET, SPLASH_GRID_BOTTOM_INSET, SPLASH_GRID_SIDE_INSET));
    bottomBar.getStyleClass().add("splash-grid-bottom");

    BorderPane root = new BorderPane();
    root.setTop(topStack);
    root.setBottom(bottomBar);
    root.getStyleClass().add("splash-screen");
    root.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

    attachLanguageChangeHandler(
        languageSelector,
        languageLabel,
        gameTileButtons,
        defaultPlayableGames,
        authoringTile,
        dataGamesLabel,
        dataGamePicker,
        playDataGameButton,
        loadAuthoringButton,
        accountRefs,
        networkPokerButton,
        onLanguageBundleChanged);

    return new Scene(root, requestedWidth, requestedHeight);
  }

  private record AccountBarRefs(
      Label guestLabel,
      Button signInBtn,
      Label emailLabel,
      Label chipsLabel,
      Button cloudBtn,
      Button logoutBtn,
      long chipBalance) {
  }

  private Button createGameTile(
      GameFileProvider.PlayableDefault game,
      Consumer<String> onGameSelected) {
    Button tile = new Button(uiText.getString(game.resourceLabelKey()));
    tile.getStyleClass().add("splash-game-tile");
    tile.setMinSize(TILE_MIN_WIDTH, TILE_MIN_HEIGHT);
    tile.setPrefHeight(TILE_PREF_HEIGHT);
    tile.setMaxHeight(TILE_PREF_HEIGHT);
    tile.setMaxWidth(Double.MAX_VALUE);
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
      Label languageLabel,
      List<Button> gameTileButtons,
      List<GameFileProvider.PlayableDefault> defaultPlayableGames,
      Button authoringTileButton,
      Label dataGamesLabel,
      ComboBox<String> dataGamePicker,
      Button playDataGameButton,
      Button loadAuthoringButton,
      AccountBarRefs accountRefs,
      Button networkPokerButton,
      Consumer<String> onLanguageBundleChanged) {
    languageSelector.setOnAction(event -> {
      LanguageOption selected = languageSelector.getValue();
      if (selected == null) {
        return;
      }
      ResourceBundle selectedBundle = ResourceBundle.getBundle(selected.bundleName());
      languageLabel.setText(selectedBundle.getString("splash.languageLabel"));
      for (int i = 0; i < gameTileButtons.size() && i < defaultPlayableGames.size(); i++) {
        gameTileButtons.get(i).setText(
            selectedBundle.getString(defaultPlayableGames.get(i).resourceLabelKey()));
      }
      authoringTileButton.setText(selectedBundle.getString("splash.tile.authoring"));
      dataGamesLabel.setText(selectedBundle.getString("splash.dataGamesLabel"));
      dataGamePicker.setPromptText(selectedBundle.getString("splash.dataGamesPrompt"));
      playDataGameButton.setText(selectedBundle.getString("splash.dataGamesPlayButton"));
      if (loadAuthoringButton != null) {
        loadAuthoringButton.setText(
            selectedBundle.getString("splash.dataGamesLoadAuthoringButton"));
      }
      if (networkPokerButton != null) {
        networkPokerButton.setText(selectedBundle.getString("splash.networkPoker"));
      }
      refreshAccountBar(accountRefs, selectedBundle);
      refreshLanguageOptions(languageSelector, selectedBundle);
      onLanguageBundleChanged.accept(selected.bundleName());
    });
  }

  private static void refreshAccountBar(AccountBarRefs refs, ResourceBundle bundle) {
    if (refs == null) {
      return;
    }
    if (refs.guestLabel() != null) {
      refs.guestLabel().setText(bundle.getString("splash.guestMode"));
    }
    if (refs.signInBtn() != null) {
      refs.signInBtn().setText(bundle.getString("splash.signIn"));
    }
    if (refs.chipsLabel() != null) {
      refs.chipsLabel().setText(
          bundle.getString("splash.chipsPrefix") + ": " + refs.chipBalance());
    }
    if (refs.cloudBtn() != null) {
      refs.cloudBtn().setText(bundle.getString("splash.cloudSaves"));
    }
    if (refs.logoutBtn() != null) {
      refs.logoutBtn().setText(bundle.getString("splash.logout"));
    }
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
