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

  /** Hex for {@link #APP_SCENE_FILL}; matches {@code .splash-screen} base in {@code /css/game.css}. */
  public static final String APP_SCENE_FILL_HEX = "#0a0818";
  /** Matches {@code .splash-screen} base in {@code /css/game.css}. */
  public static final Color APP_SCENE_FILL = Color.web(APP_SCENE_FILL_HEX);

  private SceneTheme() {}

  public static void applyGameStylesheet(Scene scene) {
    var css = SceneTheme.class.getResource("/css/game.css");
    if (css != null) {
      scene.getStylesheets().add(css.toExternalForm());
    }
    scene.setFill(APP_SCENE_FILL);
  }
}
