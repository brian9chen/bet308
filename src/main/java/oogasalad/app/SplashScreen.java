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
 * @author Allen Yao
 */
public class SplashScreen {

  private static final String ENGLISH_BUNDLE = "i18n.English";
  private static final String SPANISH_BUNDLE = "i18n.Spanish";
  private static final Path GAMES_DIR = Path.of("data/games");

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
   * Builds the splash scene with a game file picker.
   *
   * @param onGameSelected callback receiving the path to the selected game definition JSON
   * @param onLanguageChanged callback for language changes
   * @param width scene width
   * @param height scene height
   * @return splash scene
   */
  public Scene buildScene(
      Consumer<String> onGameSelected,
      Consumer<String> onLanguageChanged,
      double width,
      double height
  ) {
    return buildScene(onGameSelected, onLanguageChanged, null, width, height);
  }

  /**
   * Builds the splash scene with a game file picker and optional authoring button.
   */
  public Scene buildScene(
      Consumer<String> onGameSelected,
      Consumer<String> onLanguageChanged,
      Consumer<String> onAuthorGame,
      double width,
      double height
  ) {
    Objects.requireNonNull(onGameSelected, "onGameSelected");
    Objects.requireNonNull(onLanguageChanged, "onLanguageChanged");

    Label title = new Label(uiText.getString("splash.title"));
    title.getStyleClass().add("splash-title");

    Label subtitle = new Label(uiText.getString("splash.subtitle"));
    subtitle.getStyleClass().add("splash-subtitle");

    Label languageLabel = new Label(uiText.getString("splash.languageLabel"));
    ComboBox<LanguageOption> languageSelector = new ComboBox<>();
    languageSelector.getStyleClass().add("language-selector");
    refreshLanguageOptions(languageSelector, uiText);

    Label pickLabel = new Label("Select a game:");
    pickLabel.getStyleClass().add("splash-subtitle");

    ListView<String> gameList = new ListView<>();
    gameList.getItems().addAll(discoverGameFiles());
    gameList.setPrefHeight(150);
    gameList.setMaxWidth(360);
    if (!gameList.getItems().isEmpty()) {
      gameList.getSelectionModel().selectFirst();
    }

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

    Button authorButton = new Button(
        uiText.containsKey("splash.authorButton")
            ? uiText.getString("splash.authorButton") : "Author a Game");
    authorButton.getStyleClass().addAll("action-btn", "btn-active");
    if (onAuthorGame != null) {
      authorButton.setOnAction(event -> {
        String selected = gameList.getSelectionModel().getSelectedItem();
        String path = selected != null ? GAMES_DIR.resolve(selected).toString() : null;
        onAuthorGame.accept(path);
      });
    } else {
      authorButton.setVisible(false);
      authorButton.setManaged(false);
    }

    VBox root = new VBox(16,
        title, subtitle,
        languageLabel, languageSelector,
        pickLabel, gameList, startButton, authorButton);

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
      refreshLanguageOptions(languageSelector, selectedBundle);
      onLanguageChanged.accept(selected.bundleName());
    });

    root.setAlignment(Pos.CENTER);
    root.getStyleClass().add("splash-screen");

    return new Scene(root, width, height);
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
