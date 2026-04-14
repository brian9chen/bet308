package oogasalad.app;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;

/**
 * Startup screen that lets the user pick an authored game definition to play.
 *
 * @author Allen Yao, Andrew Li
 */
public class SplashScreen {

  private static final String ENGLISH_BUNDLE = "i18n.English";
  private static final String SPANISH_BUNDLE = "i18n.Spanish";
  private static final Path GAMES_DIR = Path.of("data/games");

  private static final double ROOT_SPACING = 16;
  private static final double GAME_LIST_PREF_HEIGHT = 150;
  private static final double GAME_LIST_MAX_WIDTH = 360;

  private final ResourceBundle uiText;

  /**
   * Creates a splash screen backed by localized UI text.
   *
   * @param uiText resource bundle for all visible text in this screen
   */
  public SplashScreen(ResourceBundle uiText) {
    this.uiText = Objects.requireNonNull(uiText, "uiText");
  }

  /**
   * Builds the splash scene with a game file picker, authoring button, and new game button.
   *
   * @param onGameSelected callback receiving the path to the selected game definition JSON
   * @param onLanguageChanged callback for language changes
   * @param onAuthorGame callback for game authoring environment
   * @param onNewGame callback to open the template picker for creating a new game
   * @param width scene width
   * @param height scene height
   * @return splash scene
   */
  public Scene buildScene(
      Consumer<String> onGameSelected,
      Consumer<String> onLanguageChanged,
      Consumer<String> onAuthorGame,
      Runnable onNewGame,
      double width,
      double height
  ) {
    Objects.requireNonNull(onGameSelected, "onGameSelected");
    Objects.requireNonNull(onLanguageChanged, "onLanguageChanged");
    Objects.requireNonNull(onAuthorGame, "onAuthorGame");
    Objects.requireNonNull(onNewGame, "onNewGame");

    Label title = createTitleLabel();
    Label subtitle = createSubtitleLabel();
    Label languageLabel = createLanguageLabel();
    ComboBox<LanguageOption> languageSelector = createLanguageSelector();
    Label pickLabel = createPickGameLabel();
    ListView<String> gameList = createGameList();

    Button startButton = createStartButton(gameList, onGameSelected);
    Button newGameButton = createNewGameButton(onNewGame);
    Button authorButton = createAuthorButton(gameList, onAuthorGame);

    VBox root = buildRootLayout(
        title, subtitle, languageLabel, languageSelector,
        pickLabel, gameList, startButton, newGameButton, authorButton);

    attachLanguageChangeHandler(
        languageSelector, title, subtitle, languageLabel, pickLabel,
        startButton, newGameButton, authorButton, onLanguageChanged);

    root.setAlignment(Pos.CENTER);
    root.getStyleClass().add("splash-screen");

    return new Scene(root, width, height);
  }

  private Label createTitleLabel() {
    Label title = new Label(uiText.getString("splash.title"));
    title.getStyleClass().add("splash-title");
    return title;
  }

  private Label createSubtitleLabel() {
    Label subtitle = new Label(uiText.getString("splash.subtitle"));
    subtitle.getStyleClass().add("splash-subtitle");
    return subtitle;
  }

  private Label createLanguageLabel() {
    return new Label(uiText.getString("splash.languageLabel"));
  }

  private ComboBox<LanguageOption> createLanguageSelector() {
    ComboBox<LanguageOption> languageSelector = new ComboBox<>();
    languageSelector.getStyleClass().add("language-selector");
    refreshLanguageOptions(languageSelector, uiText);
    return languageSelector;
  }

  private Label createPickGameLabel() {
    Label pickLabel = new Label(uiText.getString("splash.pickGameLabel"));
    pickLabel.getStyleClass().add("splash-subtitle");
    return pickLabel;
  }

  private ListView<String> createGameList() {
    ListView<String> gameList = new ListView<>();
    gameList.getItems().addAll(discoverGameFiles());
    gameList.setPrefHeight(GAME_LIST_PREF_HEIGHT);
    gameList.setMaxWidth(GAME_LIST_MAX_WIDTH);
    if (!gameList.getItems().isEmpty()) {
      gameList.getSelectionModel().selectFirst();
    }
    return gameList;
  }

  private Button createStartButton(
      ListView<String> gameList, Consumer<String> onGameSelected) {
    Button startButton = new Button(uiText.getString("splash.startButton"));
    startButton.getStyleClass().addAll("action-btn", "btn-place-bet");
    startButton.disableProperty().bind(
        gameList.getSelectionModel().selectedItemProperty().isNull());
    startButton.setOnAction(event -> {
      String selected = gameList.getSelectionModel().getSelectedItem();
      if (selected != null) {
        onGameSelected.accept(GAMES_DIR.resolve(selected).toString());
      }
    });
    return startButton;
  }

  private Button createNewGameButton(Runnable onNewGame) {
    Button newGameButton = new Button(uiText.getString("splash.newGameButton"));
    newGameButton.getStyleClass().addAll("action-btn", "btn-active");
    newGameButton.setOnAction(event -> onNewGame.run());
    return newGameButton;
  }

  private Button createAuthorButton(
      ListView<String> gameList, Consumer<String> onAuthorGame) {
    Button authorButton = new Button(uiText.getString("splash.authorButton"));
    authorButton.getStyleClass().addAll("action-btn", "btn-place-bet");
    authorButton.setOnAction(event -> {
      String selected = gameList.getSelectionModel().getSelectedItem();
      String path = selected != null ? GAMES_DIR.resolve(selected).toString() : null;
      onAuthorGame.accept(path);
    });
    return authorButton;
  }

  private VBox buildRootLayout(
      Label title,
      Label subtitle,
      Label languageLabel,
      ComboBox<LanguageOption> languageSelector,
      Label pickLabel,
      ListView<String> gameList,
      Button startButton,
      Button newGameButton,
      Button authorButton) {
    return new VBox(
        ROOT_SPACING,
        title, subtitle,
        languageLabel, languageSelector,
        pickLabel, gameList, startButton, newGameButton, authorButton);
  }

  private void attachLanguageChangeHandler(
      ComboBox<LanguageOption> languageSelector,
      Label title,
      Label subtitle,
      Label languageLabel,
      Label pickLabel,
      Button startButton,
      Button newGameButton,
      Button authorButton,
      Consumer<String> onLanguageChanged) {
    languageSelector.setOnAction(event -> {
      LanguageOption selected = languageSelector.getValue();
      if (selected == null) {
        return;
      }
      ResourceBundle selectedBundle = ResourceBundle.getBundle(selected.bundleName());
      title.setText(selectedBundle.getString("splash.title"));
      subtitle.setText(selectedBundle.getString("splash.subtitle"));
      languageLabel.setText(selectedBundle.getString("splash.languageLabel"));
      startButton.setText(selectedBundle.getString("splash.startButton"));
      newGameButton.setText(selectedBundle.getString("splash.newGameButton"));
      authorButton.setText(selectedBundle.getString("splash.authorButton"));
      pickLabel.setText(selectedBundle.getString("splash.pickGameLabel"));
      refreshLanguageOptions(languageSelector, selectedBundle);
      onLanguageChanged.accept(selected.bundleName());
    });
  }

  private List<String> discoverGameFiles() {
    if (!Files.isDirectory(GAMES_DIR)) {
      return List.of();
    }
    List<String> names = new ArrayList<>();
    try (DirectoryStream<Path> stream = Files.newDirectoryStream(GAMES_DIR, "*.json")) {
      for (Path entry : stream) {
        names.add(entry.getFileName().toString());
      }
    } catch (IOException e) {
      return List.of();
    }
    Collections.sort(names);
    return names;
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
