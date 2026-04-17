package oogasalad.view.authoring;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.util.ResourcePaths;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class AuthoringViewSmokeTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  @Test
  void constructAndAttachSceneOnFxThread() throws Exception {
    CountDownLatch done = new CountDownLatch(1);
    AtomicReference<Throwable> err = new AtomicReference<>();
    Platform.runLater(
        () -> {
          try {
            AuthoringView view = new AuthoringView(s -> {}, () -> {});
            Stage stage = new Stage();
            stage.setScene(new Scene(view, 400, 200));
            stage.close();
          } catch (Throwable t) {
            err.set(t);
          } finally {
            done.countDown();
          }
        });
    assertTrue(done.await(5, TimeUnit.SECONDS));
    assertNull(err.get());
  }

  @Test
  void loadAsTemplate_populatesViewWithoutThrowing() throws Exception {
    CountDownLatch done = new CountDownLatch(1);
    AtomicReference<Throwable> err = new AtomicReference<>();
    Platform.runLater(
        () -> {
          try {
            GameDefinitionLoader loader = new GameDefinitionLoader();
            GameDefinition def =
                loader.load(ResourcePaths.resolveDataPrefixPath("data/games/default/blackjack.json"));
            AuthoringView view = new AuthoringView(s -> {}, () -> {});
            view.loadAsTemplate(def);
            Stage stage = new Stage();
            stage.setScene(new Scene(view, 400, 200));
            stage.close();
          } catch (Throwable t) {
            err.set(t);
          } finally {
            done.countDown();
          }
        });
    assertTrue(done.await(5, TimeUnit.SECONDS));
    assertNull(err.get());
  }
}
