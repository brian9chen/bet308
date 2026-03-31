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
 * Animated startup screen (logo, loading).
 *
 * @author Allen Yao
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
   * @param onStart callback to run when the user starts the game
   * @param onLanguageChanged callback to run when language selection changes
   * @param width target scene width
   * @param height target scene height
   * @return splash scene
   */
  public Scene buildScene(
      Runnable onStart, Consumer<String> onLanguageChanged, double width, double height
  ) {
    Objects.requireNonNull(onStart, "onStart");
    Objects.requireNonNull(onLanguageChanged, "onLanguageChanged");

    Label title = new Label(uiText.getString("splash.title"));
    title.getStyleClass().add("splash-title");

    Label subtitle = new Label(uiText.getString("splash.subtitle"));
    subtitle.getStyleClass().add("splash-subtitle");

    Label languageLabel = new Label(uiText.getString("splash.languageLabel"));
    ComboBox<LanguageOption> languageSelector = new ComboBox<>();
    languageSelector.getStyleClass().add("language-selector");
    refreshLanguageOptions(languageSelector, uiText);

    Button startButton = new Button(uiText.getString("splash.startButton"));
    startButton.getStyleClass().addAll("action-btn", "btn-place-bet");
    startButton.setOnAction(event -> onStart.run());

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

    VBox root = new VBox(16, title, subtitle, languageLabel, languageSelector, startButton);
    root.setAlignment(Pos.CENTER);
    root.getStyleClass().add("splash-screen");

    return new Scene(root, width, height);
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
