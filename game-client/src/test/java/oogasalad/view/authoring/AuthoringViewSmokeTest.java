package oogasalad.view.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ResourceBundle;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.SplitPane;
import javafx.stage.Stage;
import oogasalad.app.AuthoringSession;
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
  void construct_MinimalStubsWithSession_attachesSceneOnFxThreadWithoutError() throws Exception {
    CountDownLatch done = new CountDownLatch(1);
    AtomicReference<Throwable> err = new AtomicReference<>();
    Platform.runLater(
        () -> {
          try {
            AuthoringView view = new AuthoringView(s -> {}, () -> {}, new AuthoringSession());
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
  void loadAsTemplate_BlackjackJson_completesOnFxThreadWithoutError() throws Exception {
    CountDownLatch done = new CountDownLatch(1);
    AtomicReference<Throwable> err = new AtomicReference<>();
    Platform.runLater(
        () -> {
          try {
            GameDefinitionLoader loader = new GameDefinitionLoader();
            GameDefinition def =
                loader.load(ResourcePaths.resolveDataPrefixPath("data/games/default/blackjack.json"));
            AuthoringView view = new AuthoringView(s -> {}, () -> {}, new AuthoringSession());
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

  @Test
  void fullConstructor_WithStage_SplitPaneSecondItemIsLivePreview() throws Exception {
    CountDownLatch done = new CountDownLatch(1);
    AtomicReference<Throwable> err = new AtomicReference<>();
    Platform.runLater(
        () -> {
          try {
            Stage stage = new Stage();
            ResourceBundle bundle = ResourceBundle.getBundle("i18n.English");
            AuthoringView view =
                new AuthoringView(stage, bundle, s -> {}, (d, p) -> {}, () -> {}, new AuthoringSession());
            assertEquals(2, view.getChildren().size());
            assertTrue(view.getChildren().get(1) instanceof SplitPane);
            SplitPane split = (SplitPane) view.getChildren().get(1);
            assertEquals(2, split.getItems().size());
            assertTrue(split.getItems().get(1) instanceof LivePreviewPanel);
            assertTrue(
                ((LivePreviewPanel) split.getItems().get(1))
                    .getStyleClass()
                    .contains("authoring-live-preview"));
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
