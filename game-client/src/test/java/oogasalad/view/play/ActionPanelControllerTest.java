package oogasalad.view.play;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.ResourceBundle;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.betting.ChipBettingState;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

@ExtendWith(ApplicationExtension.class)
class ActionPanelControllerTest {

  private Stage stage;
  private ExecutorService exec;
  private final ResourceBundle uiText = ResourceBundle.getBundle("i18n.English");

  @Start
  void start(Stage stage) {
    this.stage = stage;
    stage.setScene(new Scene(new Pane(), 400, 300));
    stage.show();
    exec = Executors.newSingleThreadExecutor();
  }

  @AfterEach
  void tearDown() {
    if (exec != null) {
      exec.shutdownNow();
    }
  }

  @Test
  void updateActionPanel_otherAiTurn_showsThinkingIndicator(FxRobot robot) {
    GameplaySession session = mock(GameplaySession.class);
    GameState state = mock(GameState.class);
    when(session.hasRenderableState()).thenReturn(true);
    when(session.isAwaitingInput()).thenReturn(true);
    when(session.pendingPlayerId()).thenReturn("ai-1");
    when(session.gameState()).thenReturn(state);
    when(state.players()).thenReturn(Map.of("ai-1", new PlayerState("ai-1", "AI", "ai", 0)));

    VBox panel = attachPanel(robot);
    robot.interact(
        () ->
            new ActionPanelController(
                session,
                new ChipBettingState(),
                uiText,
                stage,
                new LlmAdviceCoordinator(uiText, stage, exec),
                s -> s,
                (action, inputs) -> {},
                () -> {},
                () -> {})
                .updateActionPanel(panel, "viewer"));

    assertEquals(1, panel.getChildren().size());
    assertTrue(panel.getChildren().getFirst() instanceof javafx.scene.layout.HBox);
    Label label = (Label) ((javafx.scene.layout.HBox) panel.getChildren().getFirst()).getChildren().get(1);
    assertEquals(uiText.getString("ai.thinking"), label.getText());
  }

  @Test
  void updateActionPanel_plainActionWithoutInputs_handlesImmediately(FxRobot robot) {
    GameplaySession session = mock(GameplaySession.class);
    when(session.hasRenderableState()).thenReturn(true);
    when(session.isAwaitingInput()).thenReturn(true);
    when(session.pendingPlayerId()).thenReturn("p1");
    when(session.allowedActions()).thenReturn(List.of("call"));
    when(session.pendingActionInputs()).thenReturn(null);

    AtomicBoolean applied = new AtomicBoolean(false);
    VBox panel = attachPanel(robot);
    robot.interact(
        () ->
            new ActionPanelController(
                session,
                new ChipBettingState(),
                uiText,
                stage,
                new LlmAdviceCoordinator(uiText, stage, exec),
                String::toUpperCase,
                (action, inputs) -> {},
                () -> {},
                () -> applied.set(true))
                .updateActionPanel(panel, "p1"));

    VBox column = (VBox) panel.getChildren().getFirst();
    Button callButton = (Button) column.getChildren().getFirst();
    assertEquals("CALL", callButton.getText());

    robot.interact(callButton::fire);

    verify(session).handleAction("call", null);
    assertTrue(applied.get());
  }

  @Test
  void updateActionPanel_plainActionWithNonNumberInputs_routesToDialogHandler(FxRobot robot) {
    GameplaySession session = mock(GameplaySession.class);
    List<Map<String, Object>> inputs = List.of(Map.of("name", "target", "type", "string"));
    when(session.hasRenderableState()).thenReturn(true);
    when(session.isAwaitingInput()).thenReturn(true);
    when(session.pendingPlayerId()).thenReturn("p1");
    when(session.allowedActions()).thenReturn(List.of("swap"));
    when(session.pendingActionInputs()).thenReturn(Map.of("swap", inputs));

    AtomicReference<String> actionRef = new AtomicReference<>();
    AtomicReference<List<Map<String, Object>>> inputsRef = new AtomicReference<>();
    VBox panel = attachPanel(robot);
    robot.interact(
        () ->
            new ActionPanelController(
                session,
                new ChipBettingState(),
                uiText,
                stage,
                new LlmAdviceCoordinator(uiText, stage, exec),
                s -> s,
                (action, suppliedInputs) -> {
                  actionRef.set(action);
                  inputsRef.set(suppliedInputs);
                },
                () -> {},
                () -> {})
                .updateActionPanel(panel, "p1"));

    Button swapButton = (Button) ((VBox) panel.getChildren().getFirst()).getChildren().getFirst();
    robot.interact(swapButton::fire);

    assertEquals("swap", actionRef.get());
    assertSame(inputs, inputsRef.get());
    verify(session, never()).handleAction(eq("swap"), org.mockito.ArgumentMatchers.any());
  }

  @Test
  void updateActionPanel_exitAction_runsExitCallback(FxRobot robot) {
    GameplaySession session = mock(GameplaySession.class);
    when(session.hasRenderableState()).thenReturn(true);
    when(session.isAwaitingInput()).thenReturn(true);
    when(session.pendingPlayerId()).thenReturn("p1");
    when(session.allowedActions()).thenReturn(List.of("exit"));
    when(session.pendingActionInputs()).thenReturn(Map.of());

    AtomicBoolean exited = new AtomicBoolean(false);
    VBox panel = attachPanel(robot);
    robot.interact(
        () ->
            new ActionPanelController(
                session,
                new ChipBettingState(),
                uiText,
                stage,
                new LlmAdviceCoordinator(uiText, stage, exec),
                s -> s,
                (action, inputs) -> {},
                () -> exited.set(true),
                () -> {})
                .updateActionPanel(panel, "p1"));

    Button exitButton = (Button) ((VBox) panel.getChildren().getFirst()).getChildren().getFirst();
    robot.interact(exitButton::fire);

    assertTrue(exited.get());
  }

  @Test
  void updateActionPanel_authoredEngineAddsAskAi_andChipActionsCreateBettingPanel(FxRobot robot) {
    AuthoredGameEngine engine = mock(AuthoredGameEngine.class);
    when(engine.hasRenderableState()).thenReturn(true);
    when(engine.isAwaitingInput()).thenReturn(true);
    when(engine.pendingPlayerId()).thenReturn("p1");
    when(engine.allowedActions()).thenReturn(List.of("playCard"));
    when(engine.pendingActionInputs()).thenReturn(Map.of());

    VBox authoredPanel = attachPanel(robot);
    robot.interact(
        () ->
            new ActionPanelController(
                engine,
                new ChipBettingState(),
                uiText,
                stage,
                new LlmAdviceCoordinator(uiText, stage, exec),
                s -> s,
                (action, inputs) -> {},
                () -> {},
                () -> {})
                .updateActionPanel(authoredPanel, "p1"));

    VBox column = (VBox) authoredPanel.getChildren().getFirst();
    assertEquals(2, column.getChildren().size());
    assertTrue(column.getChildren().get(1) instanceof Button);
    assertEquals(uiText.getString("game.askAi"), ((Button) column.getChildren().get(1)).getText());

    ChipBettingState chips = new ChipBettingState();
    chips.reset();
    chips.updateChipState(20, 0);
    GameplaySession chipSession = chipSession();

    VBox chipPanel = attachPanel(robot);
    robot.interact(
        () ->
            new ActionPanelController(
                chipSession,
                chips,
                uiText,
                stage,
                new LlmAdviceCoordinator(uiText, stage, exec),
                s -> s,
                (action, inputs) -> {},
                () -> {},
                () -> {})
                .updateActionPanel(chipPanel, "p1"));

    assertEquals(1, chipPanel.getChildren().size());
    assertNotNull(chipPanel.lookup(".btn-place-bet"));
  }

  private VBox attachPanel(FxRobot robot) {
    VBox panel = new VBox();
    robot.interact(() -> ((Pane) stage.getScene().getRoot()).getChildren().setAll(panel));
    return panel;
  }

  private GameplaySession chipSession() {
    GameState state = minimalState();
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);
    return new GameplaySession() {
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
        return "p1";
      }

      @Override
      public List<String> allowedActions() {
        return List.of("bet");
      }

      @Override
      public Map<String, Object> pendingActionInputs() {
        return Map.of(
            "bet",
            List.of(Map.of("name", "amount", "type", "number", "min", 1, "max", 10)));
      }

      @Override
      public void handleAction(String action, Map<String, Object> data) {
        // not needed for this smoke path
      }

      @Override
      public void addStateListener(java.util.function.Consumer<GameState> listener) {
        // not needed for this smoke path
      }
    };
  }

  private GameState minimalState() {
    PlayerDefinition template = new PlayerDefinition(null, "Player", "human", 100);
    GameDefinition definition =
        new GameDefinition(Map.of(), Map.of(), Map.of(), Map.of(), template, Map.of(), List.of(), Map.of());
    return new GameState(definition, List.of("p1"), new Random(1));
  }
}
