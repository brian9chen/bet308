package oogasalad.view;

import javafx.scene.Scene;
import javafx.scene.paint.Color;

/**
 * Shared JavaFX scene appearance for the app: loads the main stylesheet and sets the scene
 * letterbox fill so transitions do not flash the default white {@link Scene} background.
 *
 * @author Andrew Li
 */
public final class SceneTheme {

  /** Matches {@code .splash-screen} base in {@code /css/game.css}. */
  public static final Color APP_SCENE_FILL = Color.web("#0a0818");

  private SceneTheme() {}

  public static void applyGameStylesheet(Scene scene) {
    var css = SceneTheme.class.getResource("/css/game.css");
    if (css != null) {
      scene.getStylesheets().add(css.toExternalForm());
    }
    scene.setFill(APP_SCENE_FILL);
  }
}
