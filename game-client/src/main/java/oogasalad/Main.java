package oogasalad;

import javafx.application.Application;
import javafx.stage.Stage;
import oogasalad.app.SceneManager;

/**
 * JavaFX entry point. Running this class opens a window with sample blackjack layout so you can
 * preview cards and panels before the full engine is wired. Replace the demo state in start() with
 * GameController-driven updates when the backend is ready.
 *
 * @author Allen Yao, Brian Chen, Andrew Li
 */
public class Main extends Application {

  /**
   * Starts the JavaFX application and displays the splash scene.
   *
   * @param stage primary JavaFX stage
   */
  @Override
  public void start(Stage stage) {
    SceneManager sceneManager = new SceneManager(stage);
    sceneManager.showEntry();
  }

  /**
   * Launches the JavaFX runtime.
   *
   * @param args command-line arguments
   */
  public static void main(String[] args) {
    launch(args);
  }
}
