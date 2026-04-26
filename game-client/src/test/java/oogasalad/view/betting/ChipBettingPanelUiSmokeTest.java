package oogasalad.view.betting;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.betting.ChipBettingState;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testfx.util.WaitForAsyncUtils;

class ChipBettingPanelUiSmokeTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  @Test
  void build_clickChip_thenSubmit_invokesHandleAction() {
    GameState state = minimalState();
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);

    AtomicReference<Map<String, Object>> submitted = new AtomicReference<>();
    GameplaySession session = new GameplaySession() {
      @Override
      public GameState gameState() {
        return state;
      }

      @Override
      public ExpressionEvaluator expressionEvaluator() {
        return evaluator;
      }

      @Override
      public boolean hasRenderableState() {
        return true;
      }

      @Override
      public boolean isAwaitingInput() {
        return true;
      }

      @Override
      public String pendingPlayerId() {
        return "P1";
      }

      @Override
      public List<String> allowedActions() {
        return List.of("bet");
      }

      @Override
      public Map<String, Object> pendingActionInputs() {
        return Map.of();
      }

      @Override
      public void handleAction(String action, Map<String, Object> data) {
        submitted.set(data);
      }

      @Override
      public void addStateListener(java.util.function.Consumer<GameState> listener) {
        // no-op
      }
    };

    ChipBettingState chipBetting = new ChipBettingState();
    chipBetting.reset();
    chipBetting.updateChipState(20, 0);

    ResourceBundle uiText = ResourceBundle.getBundle("i18n.English");
    AtomicReference<VBox> panelRef = new AtomicReference<>();
    AtomicReference<Stage> stageRef = new AtomicReference<>();

    Platform.runLater(() -> {
      Stage stage = new Stage();
      stageRef.set(stage);
      VBox panel =
          ChipBettingPanel.build(
              session,
              chipBetting,
              uiText,
              stage,
              "bet",
              List.of(Map.of("name", "amount", "type", "number", "min", 1, "max", 10)),
              s -> s);
      panelRef.set(panel);
    });
    WaitForAsyncUtils.waitForFxEvents();

    VBox panel = panelRef.get();
    Platform.runLater(() -> {
      Button tenChip = panel.lookupAll(".chip-btn").stream()
          .filter(n -> n instanceof Button b && "10".equals(b.getText().split("\\R", 2)[0]))
          .map(n -> (Button) n)
          .findFirst()
          .orElseThrow();
      tenChip.fire();

      Button submit = panel.lookupAll(".btn-place-bet").stream()
          .filter(n -> n instanceof Button)
          .map(n -> (Button) n)
          .findFirst()
          .orElseThrow();
      submit.fire();
    });
    WaitForAsyncUtils.waitForFxEvents();

    assertEquals(10, submitted.get().get("amount"));

    Platform.runLater(() -> stageRef.get().close());
    WaitForAsyncUtils.waitForFxEvents();
  }

  private static GameState minimalState() {
    PlayerDefinition template = new PlayerDefinition(null, "Player", "human", 100);
    GameDefinition def =
        new GameDefinition(Map.of(), Map.of(), Map.of(), Map.of(), template, Map.of(), List.of(), Map.of());
    return new GameState(def, List.of("P1"), new Random(1));
  }
}

