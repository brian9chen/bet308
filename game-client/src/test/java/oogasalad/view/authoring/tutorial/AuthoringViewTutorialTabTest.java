package oogasalad.view.authoring.tutorial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import oogasalad.app.AuthoringSession;
import oogasalad.view.authoring.AuthoringView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * @author Lydia Jung
 */
class AuthoringViewTutorialTabTest {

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
  void buildTabs_DefaultAuthoringTabs_assignsMatchingTutorialKeysToTabTitles() {
    runOnFxThread(
        () -> {
          AuthoringView view = new AuthoringView(s -> {}, () -> {}, new AuthoringSession());
          assertTrue(view.getChildren().get(1) instanceof TabPane);
          TabPane tabs = (TabPane) view.getChildren().get(1);

          List<String> expectedKeys =
              List.of(
                  "authoring.tutorial.tab.gameInfo",
                  "authoring.tutorial.tab.table",
                  "authoring.tutorial.tab.players",
                  "authoring.tutorial.tab.gameRules",
                  "authoring.tutorial.tab.pools",
                  "authoring.tutorial.tab.cardEffects",
                  "authoring.tutorial.tab.phasesProcedures");

          assertEquals(expectedKeys.size(), tabs.getTabs().size());
          for (int i = 0; i < tabs.getTabs().size(); i++) {
            Tab tab = tabs.getTabs().get(i);
            Node graphic = tab.getGraphic();
            assertTrue(graphic instanceof Label);
            assertEquals(expectedKeys.get(i), AuthoringTutorial.registeredKey(graphic));
            assertEquals("", tab.getText());
          }
        });
  }
}
