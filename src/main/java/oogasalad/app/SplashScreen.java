package oogasalad.app;

import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/**
 * Startup screen with game selection, language picker, and start button.
 *
 * @author Allen Yao
 * @author Brian Chen
 */
public class SplashScreen {

  private static final String ENGLISH_BUNDLE = "i18n.English";
  private static final String SPANISH_BUNDLE = "i18n.Spanish";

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
   * Builds and returns the splash scene.
   *
   * @param onStart callback to run when the user starts the game (receives no game type)
   * @param onLanguageChanged callback to run when language selection changes
   * @param width target scene width
   * @param height target scene height
   * @return splash scene
   * @deprecated use {@link #buildScene(Consumer, Consumer, double, double)} to receive a game type
   */
  @Deprecated
  public Scene buildScene(
      Runnable onStart, Consumer<String> onLanguageChanged, double width, double height
  ) {
    return buildScene(gameType -> onStart.run(), onLanguageChanged, width, height);
  }

  /**
   * Builds and returns the splash scene with game selection.
   *
   * @param onGameSelected callback receiving the selected game type string (e.g. "blackjack")
   * @param onLanguageChanged callback to run when language selection changes
   * @param width target scene width
   * @param height target scene height
   * @return splash scene
   */
  public Scene buildScene(
      Consumer<String> onGameSelected, Consumer<String> onLanguageChanged,
      double width, double height
  ) {
    Objects.requireNonNull(onGameSelected, "onGameSelected");
    Objects.requireNonNull(onLanguageChanged, "onLanguageChanged");

    Label title = new Label(uiText.getString("splash.title"));
    title.getStyleClass().add("splash-title");

    Label subtitle = new Label(uiText.getString("splash.subtitle"));
    subtitle.getStyleClass().add("splash-subtitle");

    Label gameLabel = new Label(resolveString("splash.gameLabel", "Game"));
    ComboBox<GameOption> gameSelector = new ComboBox<>();
    gameSelector.getStyleClass().add("game-selector");
    refreshGameOptions(gameSelector, uiText);

    Label languageLabel = new Label(uiText.getString("splash.languageLabel"));
    ComboBox<LanguageOption> languageSelector = new ComboBox<>();
    languageSelector.getStyleClass().add("language-selector");
    refreshLanguageOptions(languageSelector, uiText);

    Button startButton = new Button(resolveString("splash.startButton", "Start"));
    startButton.getStyleClass().addAll("action-btn", "btn-place-bet");
    startButton.setOnAction(event -> {
      GameOption selected = gameSelector.getValue();
      String gameType = (selected != null) ? selected.gameType() : "blackjack";
      onGameSelected.accept(gameType);
    });

    languageSelector.setOnAction(event -> {
      LanguageOption selected = languageSelector.getValue();
      if (selected == null) {
        return;
      }
      ResourceBundle selectedBundle = ResourceBundle.getBundle(selected.bundleName());
      title.setText(selectedBundle.getString("splash.title"));
      subtitle.setText(selectedBundle.getString("splash.subtitle"));
      gameLabel.setText(resolveString(selectedBundle, "splash.gameLabel", "Game"));
      languageLabel.setText(selectedBundle.getString("splash.languageLabel"));
      startButton.setText(resolveString(selectedBundle, "splash.startButton", "Start"));
      refreshLanguageOptions(languageSelector, selectedBundle);
      refreshGameOptions(gameSelector, selectedBundle);
      onLanguageChanged.accept(selected.bundleName());
    });

    VBox root = new VBox(16,
        title, subtitle, gameLabel, gameSelector, languageLabel, languageSelector, startButton);
    root.setAlignment(Pos.CENTER);
    root.getStyleClass().add("splash-screen");

    return new Scene(root, width, height);
  }

  private void refreshGameOptions(ComboBox<GameOption> gameSelector, ResourceBundle bundle) {
    GameOption blackjack = new GameOption(
        "blackjack", resolveString(bundle, "game.option.blackjack", "Blackjack"));
    GameOption poker = new GameOption(
        "poker", resolveString(bundle, "game.option.poker", "Poker"));
    String previousType = (gameSelector.getValue() != null)
        ? gameSelector.getValue().gameType() : "blackjack";
    gameSelector.getItems().setAll(blackjack, poker);
    gameSelector.setValue("poker".equals(previousType) ? poker : blackjack);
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

  private String resolveString(String key, String fallback) {
    return resolveString(uiText, key, fallback);
  }

  private static String resolveString(ResourceBundle bundle, String key, String fallback) {
    return bundle.containsKey(key) ? bundle.getString(key) : fallback;
  }

  private record LanguageOption(String bundleName, String displayText) {
    @Override
    public String toString() {
      return displayText;
    }
  }

  private record GameOption(String gameType, String displayText) {
    @Override
    public String toString() {
      return displayText;
    }
  }
}
