package oogasalad.view.dialogs;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Collections;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

@ExtendWith(ApplicationExtension.class)
class ChipWalletDialogTest {

  private Stage stage;

  @Start
  void start(Stage stage) {
    this.stage = stage;
    stage.setScene(new Scene(new Pane(), 1, 1));
    stage.show();
  }

  @Test
  void show_WhenUserConfirmsDeltaDifferentFromCurrent_InvokesCallbackWithNewBalance(FxRobot robot)
      throws Exception {
    ResourceBundle uiText =
        mapBundle(
            Map.of(
                "profile.chipWalletTitle",
                "Adjust",
                "profile.chipWalletDisclaimer",
                "Disclaimer",
                "profile.chipWalletCurrent",
                "Current",
                "profile.chipWalletDeltaPrompt",
                "Delta"));

    long current = 1000L;
    AtomicLong callbackValue = new AtomicLong(Long.MIN_VALUE);
    CountDownLatch latch = new CountDownLatch(1);

    CompletableFuture<Void> shown = new CompletableFuture<>();
    Platform.runLater(
        () -> {
          ChipWalletDialog.show(
              stage,
              uiText,
              current,
              newBalance -> {
                callbackValue.set(newBalance);
                latch.countDown();
              });
          shown.complete(null);
        });
    waitUntilDialogRenders(robot);

    TextField deltaField = robot.lookup(".dialog-pane .text-field").queryAs(TextField.class);
    robot.interact(() -> deltaField.setText("250"));
    WaitForAsyncUtils.waitForFxEvents();
    assertEquals("250", deltaField.getText());

    clickOnDialogButton(robot, "OK");
    WaitForAsyncUtils.waitForFxEvents();

    assertEquals(true, latch.await(5, TimeUnit.SECONDS));
    assertEquals(1250L, callbackValue.get());
  }

  @Test
  void show_WhenUserConfirmsNoChange_DoesNotInvokeCallback(FxRobot robot) throws Exception {
    ResourceBundle uiText =
        mapBundle(
            Map.of(
                "profile.chipWalletTitle",
                "Adjust",
                "profile.chipWalletDisclaimer",
                "Disclaimer",
                "profile.chipWalletCurrent",
                "Current",
                "profile.chipWalletDeltaPrompt",
                "Delta"));

    long current = 1000L;
    AtomicLong callbackValue = new AtomicLong(Long.MIN_VALUE);
    CountDownLatch latch = new CountDownLatch(1);

    Platform.runLater(
        () ->
            ChipWalletDialog.show(
                stage,
                uiText,
                current,
                newBalance -> {
                  callbackValue.set(newBalance);
                  latch.countDown();
                }));
    waitUntilDialogRenders(robot);

    TextField deltaField = robot.lookup(".dialog-pane .text-field").queryAs(TextField.class);
    robot.interact(() -> deltaField.setText("0"));
    WaitForAsyncUtils.waitForFxEvents();

    clickOnDialogButton(robot, "OK");
    WaitForAsyncUtils.waitForFxEvents();

    assertEquals(false, latch.await(500, TimeUnit.MILLISECONDS));
    assertEquals(Long.MIN_VALUE, callbackValue.get());
  }

  @Test
  void show_WhenUserEntersInvalidDelta_DoesNotInvokeCallback(FxRobot robot) throws Exception {
    ResourceBundle uiText =
        mapBundle(
            Map.of(
                "profile.chipWalletTitle",
                "Adjust",
                "profile.chipWalletDisclaimer",
                "Disclaimer",
                "profile.chipWalletCurrent",
                "Current",
                "profile.chipWalletDeltaPrompt",
                "Delta"));

    long current = 1000L;
    AtomicLong callbackValue = new AtomicLong(Long.MIN_VALUE);
    CountDownLatch latch = new CountDownLatch(1);

    Platform.runLater(
        () ->
            ChipWalletDialog.show(
                stage,
                uiText,
                current,
                newBalance -> {
                  callbackValue.set(newBalance);
                  latch.countDown();
                }));
    waitUntilDialogRenders(robot);

    TextField deltaField = robot.lookup(".dialog-pane .text-field").queryAs(TextField.class);
    robot.interact(() -> deltaField.setText("not-a-number"));
    WaitForAsyncUtils.waitForFxEvents();

    clickOnDialogButton(robot, "OK");
    WaitForAsyncUtils.waitForFxEvents();

    assertEquals(false, latch.await(500, TimeUnit.MILLISECONDS));
    assertEquals(Long.MIN_VALUE, callbackValue.get());
  }

  private static ResourceBundle mapBundle(Map<String, String> map) {
    return new ResourceBundle() {
      @Override
      protected Object handleGetObject(String key) {
        return map.getOrDefault(key, key);
      }

      @Override
      public java.util.Enumeration<String> getKeys() {
        return Collections.enumeration(map.keySet());
      }
    };
  }

  private static void clickOnDialogButton(FxRobot robot, String text) {
    Button b =
        robot
            .lookup(".dialog-pane .button")
            .match(n -> n instanceof Button btn && text.equals(btn.getText()))
            .queryAs(Button.class);
    robot.clickOn(b);
  }

  private static void waitUntilDialogRenders(FxRobot robot) {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
    while (System.nanoTime() < deadline) {
      if (!robot.lookup(".dialog-pane").queryAll().isEmpty()) {
        WaitForAsyncUtils.waitForFxEvents();
        return;
      }
      WaitForAsyncUtils.sleep(50, TimeUnit.MILLISECONDS);
    }
    throw new AssertionError("DialogPane did not render within timeout");
  }
}

