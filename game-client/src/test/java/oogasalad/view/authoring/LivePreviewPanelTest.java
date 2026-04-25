package oogasalad.view.authoring;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.util.ResourcePaths;
import oogasalad.view.board.AuthoredTableView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LivePreviewPanelTest {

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

  private static GameDefinition loadBlackjack() {
    try {
      GameDefinitionLoader loader = new GameDefinitionLoader();
      return loader.load(ResourcePaths.resolveDataPrefixPath("data/games/default/blackjack.json"));
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private static GameDefinition loadPoker() {
    try {
      GameDefinitionLoader loader = new GameDefinitionLoader();
      return loader.load(ResourcePaths.resolveDataPrefixPath("data/games/poker.json"));
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private static ScrollPane findTableScroll(LivePreviewPanel panel) {
    return panel.lookupAll(".authoring-live-preview-scroll").stream()
        .filter(ScrollPane.class::isInstance)
        .map(n -> (ScrollPane) n)
        .findFirst()
        .orElseThrow();
  }

  private static AuthoredGameEngine engineField(LivePreviewPanel panel) {
    try {
      Field f = LivePreviewPanel.class.getDeclaredField("engine");
      f.setAccessible(true);
      return (AuthoredGameEngine) f.get(panel);
    } catch (ReflectiveOperationException e) {
      throw new RuntimeException(e);
    }
  }

  @Test
  void rebuildFromEditor_BlackjackDefinition_usesTableViewAndSingleStepMode() {
    AtomicReference<GameDefinition> ref = new AtomicReference<>(loadBlackjack());

    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          stage.setScene(new Scene(new Region(), 1, 1));
          LivePreviewPanel panel =
              new LivePreviewPanel(
                  stage, EN, ref::get, () -> Path.of("blackjack.json"), (d, p) -> {});

          assertTrue(
              panel.getStyleClass().stream().anyMatch(s -> s.contains("authoring-live-preview")));

          panel.rebuildFromEditor();

          ScrollPane scroll = findTableScroll(panel);
          assertTrue(scroll.getContent() instanceof AuthoredTableView);

          AuthoredGameEngine engine = engineField(panel);
          assertNotNull(engine);
          assertTrue(engine.interpreter().isSingleStepMode());

          stage.close();
        });
  }

  @Test
  void rebuildFromEditor_PokerDefinition_usesTableScrollWithAuthoredTable() {
    AtomicReference<GameDefinition> ref = new AtomicReference<>(loadPoker());

    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          stage.setScene(new Scene(new Region(), 1, 1));
          LivePreviewPanel panel =
              new LivePreviewPanel(
                  stage, EN, ref::get, () -> Path.of("poker.json"), (d, p) -> {});

          panel.rebuildFromEditor();

          assertTrue(findTableScroll(panel).getContent() instanceof AuthoredTableView);
          stage.close();
        });
  }

  @Test
  void rebuildFromEditor_InvalidGameDefinition_showsLabelAndNoEngine() {
    GameDefinition invalid =
        new GameDefinition(
            Map.of(),
            Map.of(),
            Map.of(),
            Map.of(),
            null,
            Map.of(),
            List.of(),
            Map.of(),
            Map.of(),
            null,
            null,
            Map.of(),
            new GameMeta("x", "", 1, 4, "general", null),
            Map.of());

    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          stage.setScene(new Scene(new Region(), 1, 1));
          LivePreviewPanel panel =
              new LivePreviewPanel(
                  stage, EN, () -> invalid, () -> Path.of("game.json"), (d, p) -> {});

          panel.rebuildFromEditor();

          assertTrue(findTableScroll(panel).getContent() instanceof Label);
          assertTrue(engineField(panel) == null);
          stage.close();
        });
  }

  @Test
  void quickPlayButtonClicked_passesCurrentDefinitionAndPathToHandler() {
    AtomicReference<GameDefinition> defRef = new AtomicReference<>(loadBlackjack());
    AtomicReference<GameDefinition> capturedDef = new AtomicReference<>();
    AtomicReference<Path> capturedPath = new AtomicReference<>();

    runOnFxThread(
        () -> {
          Stage stage = new Stage();
          stage.setScene(new Scene(new Region(), 1, 1));
          LivePreviewPanel panel =
              new LivePreviewPanel(
                  stage,
                  EN,
                  defRef::get,
                  () -> Path.of("hint.json"),
                  (d, p) -> {
                    capturedDef.set(d);
                    capturedPath.set(p);
                  });

          panel.rebuildFromEditor();

          Button quick = null;
          for (Node n : panel.lookupAll("Button")) {
            if (n instanceof Button b && "Quick play".equals(b.getText())) {
              quick = b;
              break;
            }
          }
          assertNotNull(quick);
          quick.fire();

          assertNotNull(capturedDef.get());
          assertNotNull(capturedPath.get());
          assertTrue(capturedPath.get().toString().contains("hint"));
          stage.close();
        });
  }
}
