package oogasalad.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.ResourceBundle;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.util.ResourcePaths;
import oogasalad.view.play.GameSessionPresenter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Tests {@link GameplaySessionLauncher} ordering and scene wiring.
 *
 * @author Lydia Jung
 */
class GameplaySessionLauncherTest {

  private static final String BLACKJACK_JSON = "data/games/default/blackjack.json";

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }

  private static void runOnFxThread(Runnable action) {
    if (Platform.isFxApplicationThread()) {
      action.run();
      return;
    }
    CompletableFuture<Void> done = new CompletableFuture<>();
    Platform.runLater(
        () -> {
          try {
            action.run();
            done.complete(null);
          } catch (Throwable t) {
            done.completeExceptionally(t);
          }
        });
    done.join();
  }

  @Test
  void constructor_nullGameplaySessionManager_throws() {
    runOnFxThread(
        () ->
            assertThrows(
                NullPointerException.class,
                () -> new GameplaySessionLauncher(null, new Stage(), () -> {})));
  }

  @Test
  void constructor_nullPrimaryStage_throws() {
    runOnFxThread(
        () ->
            assertThrows(
                NullPointerException.class,
                () -> new GameplaySessionLauncher(new GameplaySessionManager(), null, () -> {})));
  }

  @Test
  void constructor_nullOnExit_throws() {
    runOnFxThread(
        () ->
            assertThrows(
                NullPointerException.class,
                () ->
                    new GameplaySessionLauncher(new GameplaySessionManager(), new Stage(), null)));
  }

  private static ResourceBundle english() {
    return ResourceBundle.getBundle("i18n.English");
  }

  @Test
  void presentGameplay_AfterPresenterBeforeSceneThenAttachThenStart_OrderCompletes() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          GameplaySessionManager gsm = new GameplaySessionManager();
          gsm.chipBetting().reset();
          GameplaySessionLauncher launcher =
              new GameplaySessionLauncher(gsm, stage, () -> {});

          Path path = ResourcePaths.resolveDataPrefixPath(BLACKJACK_JSON);
          GameDefinition def;
          try {
            def = new GameDefinitionLoader().load(path);
          } catch (IOException e) {
            throw new RuntimeException(e);
          }
          String playerName = english().getString("player.you");
          AuthoredGameEngine engine =
              new AuthoredGameEngine(def, List.of(playerName), new Random());
          gsm.applyChipBalanceToEngine(engine, playerName, 0L, true);

          AtomicInteger phase = new AtomicInteger(0);
          launcher.presentGameplay(
              english(),
              engine,
              playerName,
              BLACKJACK_JSON,
              p -> {
                assertEquals(0, phase.getAndSet(1));
                p.configureEngine(engine);
              },
              (p, w, h) -> {
                assertEquals(1, phase.getAndSet(2));
                return p.buildScene(w, h);
              },
              "t",
              400,
              300,
              (sc, title) -> {
                assertEquals(2, phase.getAndSet(3));
                assertEquals("t", title);
                stage.setScene(sc);
              },
              () -> assertEquals(3, phase.getAndSet(4)));

          assertEquals(4, phase.get());
          gsm.closeAndClearSession();
          stage.close();
        });
  }

  @Test
  void presentGameplay_LocalBuildScene_SceneDimensionsMatch() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          GameplaySessionManager gsm = new GameplaySessionManager();
          gsm.chipBetting().reset();
          GameplaySessionLauncher launcher =
              new GameplaySessionLauncher(gsm, stage, () -> {});

          Path path = ResourcePaths.resolveDataPrefixPath(BLACKJACK_JSON);
          GameDefinition def;
          try {
            def = new GameDefinitionLoader().load(path);
          } catch (IOException e) {
            throw new RuntimeException(e);
          }
          String playerName = english().getString("player.you");
          AuthoredGameEngine engine =
              new AuthoredGameEngine(def, List.of(playerName), new Random());
          gsm.applyChipBalanceToEngine(engine, playerName, 0L, true);

          launcher.presentGameplay(
              english(),
              engine,
              playerName,
              BLACKJACK_JSON,
              p -> p.configureEngine(engine),
              GameSessionPresenter::buildScene,
              "t",
              640,
              480,
              (sc, t) -> stage.setScene(sc),
              () -> {});

          Scene scene = stage.getScene();
          assertEquals(640, scene.getWidth());
          assertEquals(480, scene.getHeight());
          assertTrue(scene.getRoot().getStyleClass().contains("game-view"));

          gsm.closeAndClearSession();
          stage.close();
        });
  }
}
