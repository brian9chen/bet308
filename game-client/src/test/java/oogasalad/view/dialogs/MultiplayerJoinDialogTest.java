package oogasalad.view.dialogs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.scene.Scene;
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
class MultiplayerJoinDialogTest {

  private Stage stage;

  @Start
  void start(Stage stage) {
    this.stage = stage;
    stage.setScene(new Scene(new Pane(), 1, 1));
    stage.show();
  }

  @Test
  void show_WhenUserProvidesRoomAndName_ReturnsJoinRoomRequest(FxRobot robot) {
    ResourceBundle uiText =
        mapBundle(
            Map.of(
                "multiplayer.joinTitle",
                "Join",
                "multiplayer.joinRoomIdPrompt",
                "Room ID",
                "network.poker.namePrompt",
                "Display name"));

    CompletableFuture<Optional<MultiplayerJoinDialog.JoinRoomRequest>> resultFuture =
        new CompletableFuture<>();
    Platform.runLater(() -> resultFuture.complete(MultiplayerJoinDialog.show(stage, uiText, "")));
    waitUntilDialogRenders(robot);

    TextField roomField =
        robot.lookup("#" + MultiplayerJoinDialog.ROOM_FIELD_ID).queryAs(TextField.class);
    TextField nameField =
        robot.lookup("#" + MultiplayerJoinDialog.NAME_FIELD_ID).queryAs(TextField.class);

    robot.interact(
        () -> {
          roomField.setText("ROOM-123");
          nameField.setText("Alice");
        });
    WaitForAsyncUtils.waitForFxEvents();

    robot.clickOn("OK");
    WaitForAsyncUtils.waitForFxEvents();

    Optional<MultiplayerJoinDialog.JoinRoomRequest> result =
        resultFuture.join();
    assertTrue(result.isPresent());
    assertEquals("ROOM-123", result.get().roomId());
    assertEquals("Alice", result.get().displayName());
  }

  @Test
  void show_WhenDefaultNameProvided_NameFieldPrefilled(FxRobot robot) {
    ResourceBundle uiText =
        mapBundle(
            Map.of(
                "multiplayer.joinTitle",
                "Join",
                "multiplayer.joinRoomIdPrompt",
                "Room ID",
                "network.poker.namePrompt",
                "Display name"));

    CompletableFuture<Optional<MultiplayerJoinDialog.JoinRoomRequest>> resultFuture =
        new CompletableFuture<>();
    Platform.runLater(
        () -> resultFuture.complete(MultiplayerJoinDialog.show(stage, uiText, "PreFilled")));
    waitUntilDialogRenders(robot);

    TextField roomField =
        robot.lookup("#" + MultiplayerJoinDialog.ROOM_FIELD_ID).queryAs(TextField.class);
    TextField nameField =
        robot.lookup("#" + MultiplayerJoinDialog.NAME_FIELD_ID).queryAs(TextField.class);

    assertEquals("PreFilled", nameField.getText());

    robot.interact(() -> roomField.setText("RID"));
    WaitForAsyncUtils.waitForFxEvents();
    robot.clickOn("OK");
    WaitForAsyncUtils.waitForFxEvents();

    Optional<MultiplayerJoinDialog.JoinRoomRequest> result = resultFuture.join();
    assertTrue(result.isPresent());
    assertEquals("RID", result.get().roomId());
    assertEquals("PreFilled", result.get().displayName());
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

