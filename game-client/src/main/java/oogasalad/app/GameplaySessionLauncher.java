package oogasalad.app;

import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javafx.scene.Scene;
import javafx.stage.Stage;
import oogasalad.model.engine.GameplaySession;
import oogasalad.view.play.GameSessionPresenter;

/**
 * Shared activate -> presenter -> scene -> primary-stage attach -> start sequence for gameplay.
 *
 * @author Lydia Jung
 */
public final class GameplaySessionLauncher {

  @FunctionalInterface
  public interface PresenterSceneFactory {
    Scene build(GameSessionPresenter presenter, double width, double height);
  }

  private final GameplaySessionManager gameplaySessionManager;
  private final Stage primaryStage;
  private final Runnable onExitFromGame;

  public GameplaySessionLauncher(
      GameplaySessionManager gameplaySessionManager,
      Stage primaryStage,
      Runnable onExitFromGame) {
    this.gameplaySessionManager = Objects.requireNonNull(gameplaySessionManager);
    this.primaryStage = Objects.requireNonNull(primaryStage);
    this.onExitFromGame = Objects.requireNonNull(onExitFromGame);
  }

  public void presentGameplay(
      ResourceBundle uiText,
      GameplaySession session,
      String playerId,
      String pathHint,
      Consumer<GameSessionPresenter> afterPresenterBuilt,
      PresenterSceneFactory sceneFactory,
      String windowTitle,
      double width,
      double height,
      BiConsumer<Scene, String> attachPrimaryScene,
      Runnable startGameplay) {
    gameplaySessionManager.activateSession(session, playerId);
    GameSessionPresenter presenter =
        gameplaySessionManager.buildPresenter(
            session, playerId, pathHint, uiText, primaryStage, onExitFromGame);
    afterPresenterBuilt.accept(presenter);
    Scene scene = sceneFactory.build(presenter, width, height);
    attachPrimaryScene.accept(scene, windowTitle);
    startGameplay.run();
  }
}
