package oogasalad.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ResourceBundle;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import oogasalad.net.AccountSession;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

/**
 * Exercises {@link AccountInteractionCoordinator} methods that show modal dialogs, using TestFX
 * where needed for non-blocking interaction.
 */
@ExtendWith({ApplicationExtension.class, MockitoExtension.class})
class AccountInteractionCoordinatorDialogTest {

  private static final String JOIN_ROOM_FIELD = "multiplayer-join-room-id";
  private static final String JOIN_NAME_FIELD = "multiplayer-join-display-name";

  @Mock private AccountSessionManager accountSessionManager;

  private Stage stage;

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }

  @Start
  void start(Stage primary) {
    this.stage = primary;
    stage.setScene(new Scene(new Pane(), 400, 300));
    stage.getScene().getStylesheets().add("data:application/css,");
    stage.show();
  }

  @Test
  void openJoinMultiplayerRoomDialog_guest_nameFieldDefaultIsEmpty(FxRobot robot) {
    when(accountSessionManager.accountSession()).thenReturn(AccountSession.guestSession());
    when(accountSessionManager.uiText()).thenReturn(ResourceBundle.getBundle("i18n.English"));
    AccountInteractionCoordinator coord =
        new AccountInteractionCoordinator(stage, accountSessionManager);
    Platform.runLater(
        () ->
            coord.openJoinMultiplayerRoomDialog(
                (roomId, displayName) -> {
                  throw new AssertionError("should not confirm");
                }));
    WaitForAsyncUtils.waitForFxEvents();
    waitForJoinDialog(robot);
    TextField nameField =
        robot.lookup("#" + JOIN_NAME_FIELD).queryAs(TextField.class);
    assertEquals("", nameField.getText().trim());
    robot.clickOn("Cancel");
    WaitForAsyncUtils.waitForFxEvents();
  }

  @Test
  void openJoinMultiplayerRoomDialog_authenticated_prefillsEmailAsDefaultName(FxRobot robot) {
    when(accountSessionManager.accountSession())
        .thenReturn(
            new AccountSession(false, "t", 1L, "prefill@test.edu", "Display", 0L, "en", "av"));
    when(accountSessionManager.uiText()).thenReturn(ResourceBundle.getBundle("i18n.English"));
    AccountInteractionCoordinator coord =
        new AccountInteractionCoordinator(stage, accountSessionManager);
    Platform.runLater(() -> coord.openJoinMultiplayerRoomDialog((r, d) -> {}));
    WaitForAsyncUtils.waitForFxEvents();
    waitForJoinDialog(robot);
    TextField nameField =
        robot.lookup("#" + JOIN_NAME_FIELD).queryAs(TextField.class);
    assertEquals("prefill@test.edu", nameField.getText().trim());
    robot.clickOn("Cancel");
    WaitForAsyncUtils.waitForFxEvents();
  }

  @Test
  void openJoinMultiplayerRoomDialog_onConfirm_invokesOnJoin(FxRobot robot)
      throws InterruptedException {
    when(accountSessionManager.accountSession()).thenReturn(AccountSession.guestSession());
    when(accountSessionManager.uiText()).thenReturn(ResourceBundle.getBundle("i18n.English"));
    AccountInteractionCoordinator coord =
        new AccountInteractionCoordinator(stage, accountSessionManager);
    AtomicReference<String> room = new AtomicReference<>();
    AtomicReference<String> name = new AtomicReference<>();
    CountDownLatch done = new CountDownLatch(1);
    Platform.runLater(
        () ->
            coord.openJoinMultiplayerRoomDialog(
                (r, d) -> {
                  room.set(r);
                  name.set(d);
                  done.countDown();
                }));
    WaitForAsyncUtils.waitForFxEvents();
    waitForJoinDialog(robot);
    TextField roomField =
        robot.lookup("#" + JOIN_ROOM_FIELD).queryAs(TextField.class);
    TextField nameField =
        robot.lookup("#" + JOIN_NAME_FIELD).queryAs(TextField.class);
    robot.interact(
        () -> {
          roomField.setText("ROOM-7");
          nameField.setText("TestPlayer");
        });
    WaitForAsyncUtils.waitForFxEvents();
    robot.interact(
        () -> {
          DialogPane pane = robot.lookup(".dialog-pane").queryAs(DialogPane.class);
          ((Button) pane.lookupButton(ButtonType.OK)).fire();
        });
    WaitForAsyncUtils.waitForFxEvents();
    assertTrue(done.await(10, TimeUnit.SECONDS));
    assertEquals("ROOM-7", room.get());
    assertEquals("TestPlayer", name.get());
  }

  @Test
  void openChipWalletDemoDialog_onCancel_doesNotPatch(FxRobot robot) {
    when(accountSessionManager.isAuthenticated()).thenReturn(true);
    when(accountSessionManager.uiText()).thenReturn(ResourceBundle.getBundle("i18n.English"));
    when(accountSessionManager.accountSession())
        .thenReturn(new AccountSession(false, "tok", 1L, "a@a.edu", "A", 1000L, "en", "x"));
    AccountInteractionCoordinator coord =
        new AccountInteractionCoordinator(stage, accountSessionManager);
    Platform.runLater(() -> coord.openChipWalletDemoDialog(() -> {}));
    WaitForAsyncUtils.waitForFxEvents();
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
    while (System.nanoTime() < deadline) {
      if (!robot.lookup(".dialog-pane").queryAll().isEmpty()) {
        break;
      }
      WaitForAsyncUtils.sleep(50, TimeUnit.MILLISECONDS);
    }
    assertTrue(!robot.lookup(".dialog-pane").queryAll().isEmpty());
    WaitForAsyncUtils.waitForFxEvents();
    robot.clickOn("Cancel");
    WaitForAsyncUtils.waitForFxEvents();
    verify(accountSessionManager, never()).patchProfileInBackground(any(), any(), any());
  }

  private void waitForJoinDialog(FxRobot robot) {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
    while (System.nanoTime() < deadline) {
      if (!robot.lookup("#" + JOIN_ROOM_FIELD).queryAll().isEmpty()) {
        WaitForAsyncUtils.waitForFxEvents();
        return;
      }
      WaitForAsyncUtils.sleep(50, TimeUnit.MILLISECONDS);
    }
    throw new AssertionError("Join dialog did not show");
  }
}
