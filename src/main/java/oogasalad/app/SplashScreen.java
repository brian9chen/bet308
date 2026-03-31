package oogasalad.app;

import java.util.Objects;
import java.util.ResourceBundle;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/**
 * Animated startup screen (logo, loading).
 *
 * @author Allen Yao
 */
public class SplashScreen {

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
   * @param width target scene width
   * @param height target scene height
   * @return splash scene
   */
  public Scene buildScene(Runnable onStart, double width, double height) {
    Objects.requireNonNull(onStart, "onStart");

    Label title = new Label(uiText.getString("splash.title"));
    title.getStyleClass().add("splash-title");

    Label subtitle = new Label(uiText.getString("splash.subtitle"));
    subtitle.getStyleClass().add("splash-subtitle");

    Button startButton = new Button(uiText.getString("splash.startButton"));
    startButton.getStyleClass().addAll("action-btn", "btn-place-bet");
    startButton.setOnAction(event -> onStart.run());

    VBox root = new VBox(16, title, subtitle, startButton);
    root.setAlignment(Pos.CENTER);
    root.getStyleClass().add("splash-screen");

    return new Scene(root, width, height);
  }
}
