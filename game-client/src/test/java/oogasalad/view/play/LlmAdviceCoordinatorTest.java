package oogasalad.view.play;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import oogasalad.model.advice.LLMAdviceResult;
import oogasalad.model.engine.AuthoredGameEngine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

@ExtendWith(ApplicationExtension.class)
class LlmAdviceCoordinatorTest {

  private Stage stage;
  private ExecutorService exec;

  @Start
  void start(Stage stage) {
    this.stage = stage;
    stage.setScene(new Scene(new Pane(), 1, 1));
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
  void requestAdvice_whenNotAwaitingInput_noOp(FxRobot robot) {
    ResourceBundle text = mapBundle(Map.of("game.askAiLoading", "loading", "game.askAi", "ask"));
    AuthoredGameEngine engine = mock(AuthoredGameEngine.class);
    when(engine.isAwaitingInput()).thenReturn(false);

    Button trigger = new Button("Ask");
    LlmAdviceCoordinator coord = new LlmAdviceCoordinator(text, stage, exec);

    robot.interact(
        () ->
            coord.requestAdvice(
                engine,
                "P1",
                trigger,
                (a, inputs) -> {},
                a -> {}));

    assertFalse(coord.isAdviceRequestInFlight());
    assertFalse(trigger.isDisabled());
    assertEquals("Ask", trigger.getText());
  }

  @Test
  void requestAdvice_happyPath_resetsButtonAndClearsInFlight_withoutShowingDialog(FxRobot robot) {
    ResourceBundle text = mapBundle(Map.of("game.askAiLoading", "loading", "game.askAi", "ask"));
    AuthoredGameEngine engine = mock(AuthoredGameEngine.class);

    // first check allows request; second check (after advice returns) prevents dialog
    when(engine.isAwaitingInput()).thenReturn(true, false);
    when(engine.pendingPlayerId()).thenReturn("P1", "OTHER");
    when(engine.allowedActions()).thenReturn(List.of("call", "fold"));
    when(engine.requestLLMAdvice(eq("P1"), anyList()))
        .thenReturn(new LLMAdviceResult("call", Map.of(), "r", "high", null));

    Button trigger = new Button("Ask");
    LlmAdviceCoordinator coord = new LlmAdviceCoordinator(text, stage, exec);

    robot.interact(
        () ->
            coord.requestAdvice(
                engine,
                "P1",
                trigger,
                (a, inputs) -> {},
                a -> {}));

    // request started; depending on scheduling the background work may already have finished
    assertTrue(trigger.isDisabled() || "ask".equals(trigger.getText()) || "loading".equals(trigger.getText()));

    // wait for background executor + Platform.runLater
    WaitForAsyncUtils.waitForFxEvents();
    WaitForAsyncUtils.sleep(250, java.util.concurrent.TimeUnit.MILLISECONDS);
    WaitForAsyncUtils.waitForFxEvents();

    assertFalse(coord.isAdviceRequestInFlight());
    assertFalse(trigger.isDisabled());
    assertEquals("ask", trigger.getText());
    verify(engine).requestLLMAdvice(eq("P1"), org.mockito.ArgumentMatchers.<String>anyList());
  }

  private static ResourceBundle mapBundle(Map<String, String> map) {
    return new ResourceBundle() {
      @Override
      protected Object handleGetObject(String key) {
        return map.getOrDefault(key, key);
      }

      @Override
      public java.util.Enumeration<String> getKeys() {
        return java.util.Collections.enumeration(map.keySet());
      }
    };
  }
}

