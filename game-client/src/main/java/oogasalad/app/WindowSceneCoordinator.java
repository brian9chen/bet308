package oogasalad.app;

import javafx.scene.Scene;
import javafx.scene.control.DialogPane;
import javafx.stage.Stage;

/**
 * Stage and scene sizing helper for navigation and dialog styling.
 *
 * @author Lydia Jung
 */
public class WindowSceneCoordinator {

  private final Stage primaryStage;
  private final double defaultSceneWidth;
  private final double defaultSceneHeight;
  private final double minSceneWidth;
  private final double minSceneHeight;

  public WindowSceneCoordinator(
      Stage primaryStage,
      double defaultSceneWidth,
      double defaultSceneHeight,
      double minSceneWidth,
      double minSceneHeight) {
    this.primaryStage = primaryStage;
    this.defaultSceneWidth = defaultSceneWidth;
    this.defaultSceneHeight = defaultSceneHeight;
    this.minSceneWidth = minSceneWidth;
    this.minSceneHeight = minSceneHeight;
  }

  public double primarySceneWidthForNavigation() {
    if (primaryStage.isShowing()) {
      double w = primaryStage.getWidth();
      if (!Double.isNaN(w) && w > 0) {
        return Math.max(minSceneWidth, w);
      }
    }
    return defaultSceneWidth;
  }

  public double primarySceneHeightForNavigation() {
    if (primaryStage.isShowing()) {
      double h = primaryStage.getHeight();
      if (!Double.isNaN(h) && h > 0) {
        return Math.max(minSceneHeight, h);
      }
    }
    return defaultSceneHeight;
  }

  public void setPrimaryScene(Scene scene) {
    double w = primaryStage.getWidth();
    double h = primaryStage.getHeight();
    boolean maximized = primaryStage.isMaximized();
    boolean fullscreen = primaryStage.isFullScreen();
    boolean preserveBounds =
        primaryStage.isShowing()
            && !fullscreen
            && !maximized
            && !Double.isNaN(w)
            && !Double.isNaN(h)
            && w > 0
            && h > 0;

    primaryStage.setScene(scene);

    if (fullscreen) {
      primaryStage.setFullScreen(true);
    } else if (maximized) {
      primaryStage.setMaximized(true);
    } else if (preserveBounds) {
      primaryStage.setWidth(w);
      primaryStage.setHeight(h);
    }
  }

  public void applyDialogCss(DialogPane pane) {
    if (primaryStage.getScene() != null) {
      pane.getStylesheets().addAll(primaryStage.getScene().getStylesheets());
    }
  }
}
