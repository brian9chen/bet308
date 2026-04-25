package oogasalad.view.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.SplitPane;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import oogasalad.app.AuthoringSession;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameParameter;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.util.ResourcePaths;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Ensures live preview {@code Reset} rebuilds from current authoring UI state (in-memory), not
 * from the last saved JSON file.
 */
class AuthoringViewLivePreviewResetTest {

  private static final ResourceBundle EN = ResourceBundle.getBundle("i18n.English");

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

  private static ParamPanel paramPanel(AuthoringView view) {
    try {
      Field f = AuthoringView.class.getDeclaredField("paramPanel");
      f.setAccessible(true);
      return (ParamPanel) f.get(view);
    } catch (ReflectiveOperationException e) {
      throw new RuntimeException(e);
    }
  }

  private static LivePreviewPanel livePreviewPanel(AuthoringView view) {
    SplitPane split = (SplitPane) view.getChildren().get(1);
    return (LivePreviewPanel) split.getItems().get(1);
  }

  private static AuthoredGameEngine previewEngine(LivePreviewPanel panel) {
    try {
      Field f = LivePreviewPanel.class.getDeclaredField("engine");
      f.setAccessible(true);
      return (AuthoredGameEngine) f.get(panel);
    } catch (ReflectiveOperationException e) {
      throw new RuntimeException(e);
    }
  }

  private static void fireButton(LivePreviewPanel panel, String label) {
    Button target = null;
    for (Node n : panel.lookupAll("Button")) {
      if (n instanceof Button b && label.equals(b.getText())) {
        target = b;
        break;
      }
    }
    assertNotNull(target, "button: " + label);
    target.fire();
  }

  private static int bustParam(AuthoredGameEngine engine) {
    GameParameter gp = engine.gameState().definition().params().get("bustThreshold");
    assertNotNull(gp);
    return ((Number) gp.defaultValue()).intValue();
  }

  @Test
  void resetButtonPressed_AfterBustParamEdit_rebuildsEngineWithNewBust() {
    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          stage.setScene(new Scene(new Region(), 640, 480));

          AuthoringView view =
              new AuthoringView(stage, EN, s -> {}, (d, p) -> {}, () -> {}, new AuthoringSession());

          GameDefinition blackjack;
          try {
            blackjack =
                new GameDefinitionLoader()
                    .load(ResourcePaths.resolveDataPrefixPath("data/games/default/blackjack.json"));
          } catch (java.io.IOException e) {
            throw new RuntimeException(e);
          }
          view.loadAsTemplate(blackjack);

          LivePreviewPanel live = livePreviewPanel(view);
          int bustBeforeEdit = bustParam(previewEngine(live));

          int newBust = bustBeforeEdit == 17 ? 18 : 17;
          Map<String, GameParameter> edited = new LinkedHashMap<>(view.buildDefinition().params());
          edited.put("bustThreshold", new GameParameter("number", newBust));
          paramPanel(view).load(edited);

          assertEquals(
              newBust,
              ((Number) view.buildDefinition().params().get("bustThreshold").defaultValue()).intValue(),
              "authoring state should hold the edited bust threshold");

          assertEquals(
              bustBeforeEdit,
              bustParam(previewEngine(live)),
              "before Reset, preview engine still reflects previous run until rebuild");

          fireButton(live, "Reset");

          assertEquals(newBust, bustParam(previewEngine(live)), "Reset must rebuild engine from UI");

          stage.close();
        });
  }
}
