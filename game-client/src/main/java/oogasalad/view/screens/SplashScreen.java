package oogasalad.view.screens;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import oogasalad.util.GameFileProvider;
import oogasalad.view.SceneTheme;

/**
 * Startup screen: background art (CSS), default games in a grid, entry to authoring, and
 * multiplayer create/join.
 *
 * @author Michael Setji
 * @author Brian Chen
 * @author Andrew Li
 */
public class SplashScreen {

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

  private static final double PROFILE_FAB_SIZE_PX = 72;
  private static final double PROFILE_FAB_ICON_SCALE = 1.55;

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
   *                                    grouped in combo sections ({@code default/}, {@code network/},
   *                                    and other); may be empty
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
        null,
        null,
        null,
        null,
        SceneTheme.defaultThemeId(),
        themeId -> {},
        requestedWidth,
        requestedHeight);
  }

  /**
   * @param onDataGameLoadedIntoAuthoring when non-null, adds a second "open in authoring" button
   *                                      next to the data-games Play button.
   * @param onCreateMultiplayerRoom when non-null with {@code onJoinMultiplayerRoom}, adds splash
   *                                controls for hosted and join-by-id multiplayer.
   * @param onJoinMultiplayerRoom join-by-room-id flow
   * @param onOpenNewWindow when non-null, adds a splash-level button for opening another window.
   * @param onOpenProfile when non-null, adds a bottom-right profile button (navigates to account).
   * @param profileFabAvatarId when non-null and a bundled image exists for this server avatar id,
   *                           the FAB shows that image; otherwise the generic person glyph is used.
   * @param accountChipBalance when non-null, shows this balance in the top bar (signed-in accounts).
   */
  public Scene buildScene(
      Consumer<String> onGameSelected,
      Consumer<String> onLanguageBundleChanged,
      Runnable transitionToAuthoringHandler,
      List<GameFileProvider.PlayableDefault> defaultPlayableGames,
      List<String> dataGamesRelativeToGamesRoot,
      Consumer<String> onDataGameLoadedIntoAuthoring,
      Runnable onCreateMultiplayerRoom,
      Runnable onJoinMultiplayerRoom,
      Runnable onOpenNewWindow,
      Runnable onOpenProfile,
      String profileFabAvatarId,
      Long accountChipBalance,
      double requestedWidth,
      double requestedHeight
  ) {
    return buildScene(
        onGameSelected,
        onLanguageBundleChanged,
        transitionToAuthoringHandler,
        defaultPlayableGames,
        dataGamesRelativeToGamesRoot,
        onDataGameLoadedIntoAuthoring,
        onCreateMultiplayerRoom,
        onJoinMultiplayerRoom,
        onOpenNewWindow,
        onOpenProfile,
        profileFabAvatarId,
        accountChipBalance,
        SceneTheme.defaultThemeId(),
        themeId -> {},
        requestedWidth,
        requestedHeight);
  }

  /**
   * @param onDataGameLoadedIntoAuthoring when non-null, adds a second "open in authoring" button
   *                                      next to the data-games Play button.
   * @param onCreateMultiplayerRoom when non-null with {@code onJoinMultiplayerRoom}, adds splash
   *                                controls for hosted and join-by-id multiplayer.
   * @param onJoinMultiplayerRoom join-by-room-id flow
   * @param onOpenNewWindow when non-null, adds a splash-level button for opening another window.
   * @param onOpenProfile when non-null, adds a bottom-right profile button (navigates to account).
   * @param profileFabAvatarId when non-null and a bundled image exists for this server avatar id,
   *                           the FAB shows that image; otherwise the generic person glyph is used.
   * @param accountChipBalance when non-null, shows this balance in the top bar (signed-in accounts).
   * @param selectedThemeId active theme id to preselect in the splash header.
   * @param onThemeChanged receives theme id when the user changes the theme.
   */
  public Scene buildScene(
      Consumer<String> onGameSelected,
      Consumer<String> onLanguageBundleChanged,
      Runnable transitionToAuthoringHandler,
      List<GameFileProvider.PlayableDefault> defaultPlayableGames,
      List<String> dataGamesRelativeToGamesRoot,
      Consumer<String> onDataGameLoadedIntoAuthoring,
      Runnable onCreateMultiplayerRoom,
      Runnable onJoinMultiplayerRoom,
      Runnable onOpenNewWindow,
      Runnable onOpenProfile,
      String profileFabAvatarId,
      Long accountChipBalance,
      String selectedThemeId,
      Consumer<String> onThemeChanged,
      double requestedWidth,
      double requestedHeight
  ) {
    Objects.requireNonNull(onGameSelected, "onGameSelected");
    Objects.requireNonNull(onLanguageBundleChanged, "onLanguageBundleChanged");
    Objects.requireNonNull(transitionToAuthoringHandler, "transitionToAuthoringHandler");
    Objects.requireNonNull(defaultPlayableGames, "defaultPlayableGames");
    Objects.requireNonNull(dataGamesRelativeToGamesRoot, "dataGamesRelativeToGamesRoot");
    Objects.requireNonNull(onThemeChanged, "onThemeChanged");

    Label languageLabel = createLanguageLabel();
    ComboBox<LanguageOption> languageSelector = createLanguageSelector();
    Label themeLabel = createThemeLabel();
    ComboBox<ThemeOption> themeSelector = createThemeSelector(selectedThemeId);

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

    Label chipBalanceLabel = null;
    if (accountChipBalance != null) {
      chipBalanceLabel = new Label();
      chipBalanceLabel.getStyleClass().add("splash-chip-balance");
      chipBalanceLabel.setText(
          formatChipBalanceText(uiText, accountChipBalance.longValue()));
    }
    Button openNewWindowButton = null;
    if (onOpenNewWindow != null) {
      openNewWindowButton = createOpenNewWindowButton(onOpenNewWindow);
    }
    HBox topLanguageBar = buildTopLanguageBar(
        languageLabel,
        languageSelector,
        themeLabel,
        themeSelector,
        openNewWindowButton,
        chipBalanceLabel);

    Label dataGamesLabel = new Label(uiText.getString("splash.dataGamesLabel"));
    dataGamesLabel.getStyleClass().add("splash-subtitle");

    ComboBox<DataGamePickerRow> dataGamePicker = new ComboBox<>();
    dataGamePicker.getStyleClass().add("language-selector");
    dataGamePicker.setPromptText(uiText.getString("splash.dataGamesPrompt"));
    fillDataGamePicker(dataGamePicker, dataGamesRelativeToGamesRoot, uiText);
    dataGamePicker.setCellFactory(lv -> dataGamePickerListCell());
    dataGamePicker.setButtonCell(dataGamePickerListCell());
    dataGamePicker
        .valueProperty()
        .addListener(
            (obs, oldVal, newVal) -> {
              if (newVal != null && newVal.sectionHeader()) {
                Platform.runLater(() -> dataGamePicker.setValue(oldVal));
              }
            });
    dataGamePicker.setPrefWidth(420);
    dataGamePicker.setMaxWidth(520);
    HBox.setHgrow(dataGamePicker, Priority.NEVER);
    dataGamePicker.setDisable(dataGamesRelativeToGamesRoot.isEmpty());

    Button playDataGameButton = new Button(uiText.getString("splash.dataGamesPlayButton"));
    playDataGameButton.getStyleClass().addAll("action-btn", "btn-active");
    playDataGameButton.setDisable(dataGamesRelativeToGamesRoot.isEmpty());
    playDataGameButton.setOnAction(e -> dispatchSelectedDataGame(dataGamePicker, onGameSelected));

    Button loadAuthoringButton = null;
    if (onDataGameLoadedIntoAuthoring != null) {
      loadAuthoringButton = new Button(uiText.getString("splash.dataGamesLoadAuthoringButton"));
      loadAuthoringButton.getStyleClass().add("action-btn");
      loadAuthoringButton.setDisable(dataGamesRelativeToGamesRoot.isEmpty());
      loadAuthoringButton.setOnAction(
          e -> dispatchSelectedDataGame(dataGamePicker, onDataGameLoadedIntoAuthoring));
    }

    HBox dataGamesRow = new HBox(ROOT_SPACING, dataGamesLabel, dataGamePicker, playDataGameButton);
    if (loadAuthoringButton != null) {
      dataGamesRow.getChildren().add(loadAuthoringButton);
    }
    dataGamesRow.setAlignment(Pos.CENTER);
    dataGamesRow.getStyleClass().add("splash-data-games-row");

    Button createMultiplayerButton = null;
    Button joinMultiplayerButton = null;
    VBox bottomStack = new VBox(GRID_GAP);
    bottomStack.setAlignment(Pos.CENTER);
    bottomStack.setMaxWidth(Double.MAX_VALUE);
    bottomStack.getChildren().add(dataGamesRow);
    if (onCreateMultiplayerRoom != null && onJoinMultiplayerRoom != null) {
      createMultiplayerButton = new Button(uiText.getString("splash.multiplayer.createRoom"));
      createMultiplayerButton.getStyleClass().addAll("action-btn", "btn-active");
      createMultiplayerButton.setMaxWidth(Double.MAX_VALUE);
      createMultiplayerButton.setOnAction(e -> onCreateMultiplayerRoom.run());
      joinMultiplayerButton = new Button(uiText.getString("splash.multiplayer.joinRoom"));
      joinMultiplayerButton.getStyleClass().addAll("action-btn", "btn-active");
      joinMultiplayerButton.setMaxWidth(Double.MAX_VALUE);
      joinMultiplayerButton.setOnAction(e -> onJoinMultiplayerRoom.run());
      HBox multiplayerRow = new HBox(ROOT_SPACING, createMultiplayerButton, joinMultiplayerButton);
      multiplayerRow.setAlignment(Pos.CENTER);
      multiplayerRow.setMaxWidth(Double.MAX_VALUE);
      bottomStack.getChildren().add(multiplayerRow);
    }
    bottomStack.getChildren().add(grid);

    HBox bottomBar = new HBox(bottomStack);
    bottomBar.setAlignment(Pos.CENTER);
    bottomBar.setPadding(
        new Insets(16, SPLASH_GRID_SIDE_INSET, SPLASH_GRID_BOTTOM_INSET, SPLASH_GRID_SIDE_INSET));
    bottomBar.getStyleClass().add("splash-grid-bottom");

    BorderPane root = new BorderPane();
    root.setTop(topLanguageBar);
    root.setBottom(bottomBar);
    root.getStyleClass().add("splash-screen");
    root.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

    Button profileFab = null;
    if (onOpenProfile != null) {
      profileFab = createProfileFabButton(onOpenProfile, profileFabAvatarId);
      profileFab.setTooltip(new Tooltip(uiText.getString("splash.profileFab.tooltip")));
    }

    attachLanguageChangeHandler(
        languageSelector,
        languageLabel,
        themeLabel,
        themeSelector,
        gameTileButtons,
        defaultPlayableGames,
        authoringTile,
        dataGamesLabel,
        dataGamePicker,
        dataGamesRelativeToGamesRoot,
        playDataGameButton,
        loadAuthoringButton,
        createMultiplayerButton,
        joinMultiplayerButton,
        openNewWindowButton,
        profileFab,
        chipBalanceLabel,
        accountChipBalance,
        onLanguageBundleChanged);
    attachThemeChangeHandler(themeSelector, onThemeChanged);

    if (profileFab != null) {
      StackPane overlayRoot = new StackPane();
      overlayRoot.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
      overlayRoot.getChildren().add(root);
      StackPane.setAlignment(root, Pos.CENTER);
      overlayRoot.getChildren().add(profileFab);
      StackPane.setAlignment(profileFab, Pos.BOTTOM_RIGHT);
      StackPane.setMargin(profileFab, new Insets(0, 28, 28, 0));
      return new Scene(overlayRoot, requestedWidth, requestedHeight);
    }

    return new Scene(root, requestedWidth, requestedHeight);
  }

  private HBox buildTopLanguageBar(
      Label languageLabel,
      ComboBox<LanguageOption> languageSelector,
      Label themeLabel,
      ComboBox<ThemeOption> themeSelector,
      Button openNewWindowButton,
      Label chipBalanceLabel) {
    HBox topBar = new HBox(
        ROOT_SPACING, languageLabel, languageSelector, themeLabel, themeSelector);
    topBar.setAlignment(Pos.CENTER_LEFT);
    if (openNewWindowButton != null || chipBalanceLabel != null) {
      Region spacer = new Region();
      HBox.setHgrow(spacer, Priority.ALWAYS);
      topBar.getChildren().add(spacer);
      if (openNewWindowButton != null) {
        topBar.getChildren().add(openNewWindowButton);
      }
      if (chipBalanceLabel != null) {
        topBar.getChildren().add(chipBalanceLabel);
      }
    }
    topBar.setPadding(new Insets(16, 32, 8, 32));
    topBar.getStyleClass().add("splash-language-bar");
    return topBar;
  }

  private Button createOpenNewWindowButton(Runnable onOpenNewWindow) {
    Button button = new Button(openNewWindowLabel(uiText));
    button.getStyleClass().addAll("action-btn", "btn-active", "open-new-window-button");
    button.setOnAction(e -> onOpenNewWindow.run());
    return button;
  }

  private static String formatChipBalanceText(ResourceBundle bundle, long balance) {
    return bundle.getString("splash.chipsPrefix") + ": " + String.format("%,d", balance);
  }

  private Button createProfileFabButton(Runnable onOpenProfile, String profileFabAvatarId) {
    Button btn = new Button();
    btn.getStyleClass().add("splash-profile-fab");
    btn.setMinSize(PROFILE_FAB_SIZE_PX, PROFILE_FAB_SIZE_PX);
    btn.setPrefSize(PROFILE_FAB_SIZE_PX, PROFILE_FAB_SIZE_PX);
    btn.setMaxSize(PROFILE_FAB_SIZE_PX, PROFILE_FAB_SIZE_PX);
    btn.setFocusTraversable(true);
    btn.setOnAction(e -> onOpenProfile.run());
    btn.setGraphic(buildProfileFabGraphic(profileFabAvatarId));
    return btn;
  }

  private javafx.scene.Node buildProfileFabGraphic(String profileFabAvatarId) {
    double innerDiameter = PROFILE_FAB_SIZE_PX - 8;
    return AvatarCatalog.circularBundledAvatarImageView(profileFabAvatarId, innerDiameter)
        .map(
            imageView -> {
              imageView.getStyleClass().add("splash-profile-fab-photo");
              return (javafx.scene.Node) imageView;
            })
        .orElseGet(SplashScreen::buildProfileFabPersonGlyph);
  }

  private static Group buildProfileFabPersonGlyph() {
    SVGPath icon = new SVGPath();
    icon.getStyleClass().add("splash-profile-fab-icon");
    icon.setContent(
        "M12,6c1.1,0,2,0.9,2,2s-0.9,2-2,2-2-0.9-2-2,0.9-2,2-2m0,9c2.7,0,5.8,1.29,6,2v1H6v-0.99c0.2-0.72,3.3-2.01,6-2.01m0-11C9.79,4,8,5.79,8,8s1.79,4,4,4,4-1.79,4-4S14.21,4,12,4z");
    icon.setScaleX(PROFILE_FAB_ICON_SCALE);
    icon.setScaleY(PROFILE_FAB_ICON_SCALE);
    return new Group(icon);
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
        showMissingGameAlert(game.pathStringNormalized());
        return;
      }
      onGameSelected.accept(game.pathStringNormalized());
    });
    return tile;
  }

  /**
   * Resolves the picker's current row to a normalized path under {@link GameFileProvider#GAMES_ROOT}
   * and forwards it to {@code onResolved}. Shows the standard "missing game" alert and returns
   * silently when no row is selected or the file no longer exists on disk.
   */
  private void dispatchSelectedDataGame(
      ComboBox<DataGamePickerRow> dataGamePicker, Consumer<String> onResolved) {
    String relative = selectedDataGameRelativePath(dataGamePicker);
    if (relative == null || relative.isBlank()) {
      return;
    }
    Path resolved = GameFileProvider.resolveRelativeToGamesRoot(relative);
    String normalized = resolved.toString().replace('\\', '/');
    if (!Files.isRegularFile(resolved)) {
      showMissingGameAlert(normalized);
      return;
    }
    onResolved.accept(normalized);
  }

  private void showMissingGameAlert(String pathDisplayed) {
    Alert alert = new Alert(Alert.AlertType.ERROR);
    alert.setTitle(uiText.getString("splash.missingGameTitle"));
    alert.setHeaderText(null);
    alert.setContentText(
        uiText.getString("splash.missingGameMessage") + "\n" + pathDisplayed);
    alert.showAndWait();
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

  private Label createThemeLabel() {
    Label themeLabel = new Label(uiText.getString("splash.themeLabel"));
    themeLabel.getStyleClass().add("splash-subtitle");
    return themeLabel;
  }

  private ComboBox<ThemeOption> createThemeSelector(String selectedThemeId) {
    ComboBox<ThemeOption> themeSelector = new ComboBox<>();
    themeSelector.getStyleClass().addAll("language-selector", "theme-selector");
    refreshThemeOptions(themeSelector, uiText, selectedThemeId);
    return themeSelector;
  }

  private void attachLanguageChangeHandler(
      ComboBox<LanguageOption> languageSelector,
      Label languageLabel,
      Label themeLabel,
      ComboBox<ThemeOption> themeSelector,
      List<Button> gameTileButtons,
      List<GameFileProvider.PlayableDefault> defaultPlayableGames,
      Button authoringTileButton,
      Label dataGamesLabel,
      ComboBox<DataGamePickerRow> dataGamePicker,
      List<String> dataGamesRelativeToGamesRoot,
      Button playDataGameButton,
      Button loadAuthoringButton,
      Button createMultiplayerButton,
      Button joinMultiplayerButton,
      Button openNewWindowButton,
      Button profileFab,
      Label chipBalanceLabel,
      Long accountChipBalance,
      Consumer<String> onLanguageBundleChanged) {
    languageSelector.setOnAction(event -> {
      LanguageOption selected = languageSelector.getValue();
      if (selected == null) {
        return;
      }
      ResourceBundle selectedBundle = ResourceBundle.getBundle(selected.bundleName());
      languageLabel.setText(selectedBundle.getString("splash.languageLabel"));
      themeLabel.setText(selectedBundle.getString("splash.themeLabel"));
      for (int i = 0; i < gameTileButtons.size() && i < defaultPlayableGames.size(); i++) {
        gameTileButtons.get(i).setText(
            selectedBundle.getString(defaultPlayableGames.get(i).resourceLabelKey()));
      }
      authoringTileButton.setText(selectedBundle.getString("splash.tile.authoring"));
      dataGamesLabel.setText(selectedBundle.getString("splash.dataGamesLabel"));
      dataGamePicker.setPromptText(selectedBundle.getString("splash.dataGamesPrompt"));
      fillDataGamePicker(dataGamePicker, dataGamesRelativeToGamesRoot, selectedBundle);
      playDataGameButton.setText(selectedBundle.getString("splash.dataGamesPlayButton"));
      if (loadAuthoringButton != null) {
        loadAuthoringButton.setText(
            selectedBundle.getString("splash.dataGamesLoadAuthoringButton"));
      }
      if (createMultiplayerButton != null) {
        createMultiplayerButton.setText(
            selectedBundle.getString("splash.multiplayer.createRoom"));
      }
      if (joinMultiplayerButton != null) {
        joinMultiplayerButton.setText(selectedBundle.getString("splash.multiplayer.joinRoom"));
      }
      if (openNewWindowButton != null) {
        openNewWindowButton.setText(openNewWindowLabel(selectedBundle));
      }
      if (profileFab != null) {
        Tooltip tip = profileFab.getTooltip();
        if (tip != null) {
          tip.setText(selectedBundle.getString("splash.profileFab.tooltip"));
        }
      }
      if (chipBalanceLabel != null && accountChipBalance != null) {
        chipBalanceLabel.setText(
            formatChipBalanceText(selectedBundle, accountChipBalance.longValue()));
      }
      refreshLanguageOptions(languageSelector, selectedBundle);
      refreshThemeOptions(themeSelector, selectedBundle, selectedThemeId(themeSelector));
      onLanguageBundleChanged.accept(selected.bundleName());
    });
  }

  private void attachThemeChangeHandler(
      ComboBox<ThemeOption> themeSelector, Consumer<String> onThemeChanged) {
    themeSelector.setOnAction(event -> {
      ThemeOption selected = themeSelector.getValue();
      if (selected != null) {
        onThemeChanged.accept(selected.themeId());
      }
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

  private void refreshThemeOptions(
      ComboBox<ThemeOption> themeSelector, ResourceBundle bundle, String selectedThemeId) {
    List<ThemeOption> options = new ArrayList<>();
    for (SceneTheme.ThemeDefinition theme : SceneTheme.availableThemes()) {
      options.add(new ThemeOption(theme.id(), bundle.getString(theme.displayNameKey())));
    }
    String normalizedThemeId = SceneTheme.normalizeThemeId(selectedThemeId);
    themeSelector.getItems().setAll(options);
    for (ThemeOption option : options) {
      if (option.themeId().equals(normalizedThemeId)) {
        themeSelector.setValue(option);
        return;
      }
    }
    if (!options.isEmpty()) {
      themeSelector.setValue(options.getFirst());
    }
  }

  private String selectedThemeId(ComboBox<ThemeOption> themeSelector) {
    ThemeOption selected = themeSelector.getValue();
    if (selected == null) {
      return SceneTheme.defaultThemeId();
    }
    return selected.themeId();
  }

  private static String openNewWindowLabel(ResourceBundle bundle) {
    String key = "splash.openNewWindowButton";
    if (bundle.containsKey(key)) {
      return bundle.getString(key);
    }
    return "Open New Window";
  }

  private record LanguageOption(String bundleName, String displayText) {
    @Override
    public String toString() {
      return displayText;
    }
  }

  private record ThemeOption(String themeId, String displayText) {
    @Override
    public String toString() {
      return displayText;
    }
  }

  /**
   * One row in the data-games combo: a non-selectable section title or a file entry (value holds
   * the path under {@link GameFileProvider#GAMES_ROOT}).
   */
  public record DataGamePickerRow(String relativePath, String label, boolean sectionHeader) {
    public static DataGamePickerRow section(String label) {
      return new DataGamePickerRow(null, label, true);
    }

    public static DataGamePickerRow entry(String relativePath, String label) {
      return new DataGamePickerRow(relativePath, label, false);
    }

    @Override
    public String toString() {
      return label;
    }
  }

  private static void fillDataGamePicker(
      ComboBox<DataGamePickerRow> picker,
      List<String> dataGamesRelative,
      ResourceBundle bundle) {
    DataGamePickerRow previous = picker.getValue();
    String keepPath =
        previous != null && !previous.sectionHeader() ? previous.relativePath() : null;
    picker.getItems().setAll(buildDataGamePickerRows(dataGamesRelative, bundle));
    if (keepPath != null) {
      for (DataGamePickerRow row : picker.getItems()) {
        if (!row.sectionHeader() && keepPath.equals(row.relativePath())) {
          picker.setValue(row);
          return;
        }
      }
    }
    picker.setValue(null);
  }

  private static List<DataGamePickerRow> buildDataGamePickerRows(
      List<String> paths, ResourceBundle bundle) {
    List<String> defaults = new ArrayList<>();
    List<String> networkGames = new ArrayList<>();
    List<String> others = new ArrayList<>();
    for (String p : paths) {
      String n = p.replace('\\', '/');
      if (GameFileProvider.isDefaultGamesRelativePath(n)) {
        defaults.add(n);
      } else if (GameFileProvider.isNetworkGamesRelativePath(n)) {
        networkGames.add(n);
      } else {
        others.add(n);
      }
    }
    defaults.sort(Comparator.naturalOrder());
    networkGames.sort(Comparator.naturalOrder());
    others.sort(Comparator.naturalOrder());
    List<DataGamePickerRow> rows = new ArrayList<>();
    if (!defaults.isEmpty()) {
      rows.add(DataGamePickerRow.section(bundle.getString("splash.dataGamesSectionDefault")));
      for (String rel : defaults) {
        rows.add(
            DataGamePickerRow.entry(rel, GameFileProvider.dataGamePickerLabel(rel)));
      }
    }
    if (!networkGames.isEmpty()) {
      rows.add(DataGamePickerRow.section(bundle.getString("splash.dataGamesSectionNetwork")));
      for (String rel : networkGames) {
        rows.add(DataGamePickerRow.entry(rel, GameFileProvider.dataGamePickerLabel(rel)));
      }
    }
    if (!others.isEmpty()) {
      rows.add(DataGamePickerRow.section(bundle.getString("splash.dataGamesSectionOther")));
      for (String rel : others) {
        rows.add(DataGamePickerRow.entry(rel, GameFileProvider.dataGamePickerLabel(rel)));
      }
    }
    return rows;
  }

  private static ListCell<DataGamePickerRow> dataGamePickerListCell() {
    return new ListCell<>() {
      @Override
      protected void updateItem(DataGamePickerRow item, boolean empty) {
        super.updateItem(item, empty);
        if (empty || item == null) {
          setText(null);
          setDisable(false);
          getStyleClass().remove("splash-data-game-picker-header");
          return;
        }
        setText(item.label());
        if (item.sectionHeader()) {
          setDisable(true);
          if (!getStyleClass().contains("splash-data-game-picker-header")) {
            getStyleClass().add("splash-data-game-picker-header");
          }
        } else {
          setDisable(false);
          getStyleClass().remove("splash-data-game-picker-header");
        }
      }
    };
  }

  private static String selectedDataGameRelativePath(ComboBox<DataGamePickerRow> picker) {
    DataGamePickerRow row = picker.getValue();
    if (row == null || row.sectionHeader()) {
      return null;
    }
    return row.relativePath();
  }
}
