package oogasalad.view.dialogs;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.TextField;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import oogasalad.net.GameServerClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

@ExtendWith(ApplicationExtension.class)
class MultiplayerCreateDialogTest {

  private Stage stage;

  @Start
  void start(Stage stage) {
    this.stage = stage;
    stage.setScene(new Scene(new Pane(), 1, 1));
    stage.show();
  }

  @Test
  void show_WhenUserConfirmsWithoutRequestingRoom_ReturnsEmpty(FxRobot robot) {
    ResourceBundle uiText =
        mapBundle(
            Map.ofEntries(
                Map.entry("multiplayer.createTitle", "Create"),
                Map.entry("multiplayer.gameType", "Game"),
                Map.entry("multiplayer.game.poker", "Poker"),
                Map.entry("multiplayer.game.uno", "UNO"),
                Map.entry("multiplayer.maxPlayers", "Max players"),
                Map.entry("multiplayer.smallBlind", "Small blind"),
                Map.entry("multiplayer.bigBlind", "Big blind"),
                Map.entry("multiplayer.cardsPerPlayer", "Cards per player"),
                Map.entry("multiplayer.displayName", "Display name"),
                Map.entry("network.poker.namePrompt", "Display name"),
                Map.entry("multiplayer.roomIdLabel", "Room ID"),
                Map.entry("multiplayer.roomIdAfterCreate", "Request first"),
                Map.entry("multiplayer.requestRoomOnServer", "Request room on server"),
                Map.entry("multiplayer.needRoomFirst", "Need room"),
                Map.entry("multiplayer.needRoomFirstDetail", "Need room detail"),
                Map.entry("network.poker.createRoomFailed", "Create failed"),
                Map.entry("network.poker.createRoomFailedDetail", "Create failed detail")));

    // Use a real client but avoid making any HTTP calls by not pressing "Request room on server".
    GameServerClient client = new GameServerClient("http://localhost:1");

    CompletableFuture<Optional<MultiplayerCreateDialog.CreatedRoomInfo>> resultFuture =
        new CompletableFuture<>();
    Platform.runLater(
        () -> resultFuture.complete(MultiplayerCreateDialog.show(stage, uiText, "", client)));
    waitUntilDialogRenders(robot);

    TextField nameField = findFirstEditableTextField(robot);
    robot.interact(() -> nameField.setText("HostName"));
    WaitForAsyncUtils.waitForFxEvents();

    robot.clickOn("OK");
    WaitForAsyncUtils.waitForFxEvents();

    // Dialog shows an informational alert; close it so the test can proceed.
    WaitForAsyncUtils.sleep(150, TimeUnit.MILLISECONDS);
    if (!robot.lookup(".alert").queryAll().isEmpty()) {
      robot.clickOn("OK");
      WaitForAsyncUtils.waitForFxEvents();
    }

    assertEquals(Optional.empty(), resultFuture.join());
  }

  private static TextField findFirstEditableTextField(FxRobot robot) {
    for (var node : robot.lookup(".text-field").queryAll()) {
      if (node instanceof TextField tf && tf.isEditable()) {
        return tf;
      }
    }
    throw new AssertionError("Expected an editable TextField in dialog");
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
}

