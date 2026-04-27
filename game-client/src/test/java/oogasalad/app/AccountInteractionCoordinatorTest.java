package oogasalad.app;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import oogasalad.net.AccountSession;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

/**
 * Covers {@link AccountInteractionCoordinator} branches that do not open blocking dialogs.
 */
@ExtendWith({ApplicationExtension.class, MockitoExtension.class})
class AccountInteractionCoordinatorTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }

  @Mock private AccountSessionManager accountSessionManager;

  private Stage stage;

  @Start
  void start(Stage primary) {
    this.stage = primary;
    primary.setScene(new Scene(new Pane(), 400, 300));
    primary.show();
  }

  @Test
  void openChipWalletDemoDialog_guest_returnsWithoutCallingPatch() {
    when(accountSessionManager.isAuthenticated()).thenReturn(false);
    AccountInteractionCoordinator coord =
        new AccountInteractionCoordinator(stage, accountSessionManager);
    coord.openChipWalletDemoDialog(() -> {});
    verify(accountSessionManager, never()).patchProfileInBackground(any(), any(), any());
  }

  @Test
  void openCloudSavesDialog_guest_returnsImmediately() {
    when(accountSessionManager.isAuthenticated()).thenReturn(false);
    AccountInteractionCoordinator coord =
        new AccountInteractionCoordinator(stage, accountSessionManager);
    coord.openCloudSavesDialog(s -> {}, s -> {});
    verify(accountSessionManager, never()).apiClient();
  }

  @Test
  void applyAvatarSelectionIfChanged_guestOrNullAvatar_noPatch() {
    when(accountSessionManager.isAuthenticated()).thenReturn(false);
    AccountInteractionCoordinator coord =
        new AccountInteractionCoordinator(stage, accountSessionManager);
    coord.applyAvatarSelectionIfChanged("x", () -> {});
    verify(accountSessionManager, never()).patchProfileInBackground(any(), any(), any());

    when(accountSessionManager.isAuthenticated()).thenReturn(true);
    coord.applyAvatarSelectionIfChanged(null, () -> {});
    verify(accountSessionManager, never()).patchProfileInBackground(any(), any(), any());
  }

  @Test
  void applyAvatarSelectionIfChanged_sameAvatar_skipsPatch() {
    when(accountSessionManager.isAuthenticated()).thenReturn(true);
    AccountSession session =
        new AccountSession(false, "t", 1L, "e@e.com", "d", 10L, "en", "avatarA");
    when(accountSessionManager.accountSession()).thenReturn(session);

    AccountInteractionCoordinator coord =
        new AccountInteractionCoordinator(stage, accountSessionManager);
    coord.applyAvatarSelectionIfChanged("avatarA", () -> {});
    verify(accountSessionManager, never()).patchProfileInBackground(any(), any(), any());
  }

  @Test
  void applyAvatarSelectionIfChanged_differentAvatar_requestsPatch() {
    when(accountSessionManager.isAuthenticated()).thenReturn(true);
    AccountSession session =
        new AccountSession(false, "t", 1L, "e@e.com", "d", 10L, "en", "old");
    when(accountSessionManager.accountSession()).thenReturn(session);

    AccountInteractionCoordinator coord =
        new AccountInteractionCoordinator(stage, accountSessionManager);
    coord.applyAvatarSelectionIfChanged("newAvatar", () -> {});
    verify(accountSessionManager).patchProfileInBackground(any(), any(), any());
  }
}
