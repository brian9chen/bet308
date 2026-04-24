package oogasalad.app;

import java.nio.file.Path;
import java.util.ResourceBundle;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.DialogPane;
import javafx.stage.Stage;
import oogasalad.net.AccountSession;
import oogasalad.net.ApiModels.PatchMeRequest;
import oogasalad.view.dialogs.ChipWalletDialog;
import oogasalad.view.dialogs.CloudSavesDialog;
import oogasalad.view.dialogs.MultiplayerCreateDialog;
import oogasalad.view.dialogs.MultiplayerJoinDialog;

/**
 * Coordinates account-related dialogs and profile/network actions triggered from UI screens.
 *
 * @author Allen Yao
 */
public class AccountInteractionCoordinator {

  private static final Logger LOG = Logger.getLogger(AccountInteractionCoordinator.class.getName());

  private final Stage primaryStage;
  private final AccountSessionManager accountSessionManager;

  /**
   * Creates a coordinator for account/profile and multiplayer dialog interactions.
   *
   * @param primaryStage owner stage used for dialog modality and CSS
   * @param accountSessionManager session/profile manager used for account state and API calls
   */
  public AccountInteractionCoordinator(
      Stage primaryStage, AccountSessionManager accountSessionManager) {
    this.primaryStage = primaryStage;
    this.accountSessionManager = accountSessionManager;
  }

  /**
   * Opens the chip wallet dialog for authenticated users and patches the profile on submit.
   *
   * @param onProfileUpdated callback executed after a successful profile update
   */
  public void openChipWalletDemoDialog(Runnable onProfileUpdated) {
    if (!accountSessionManager.isAuthenticated()) {
      return;
    }
    ChipWalletDialog.show(
        primaryStage, uiText(), accountSession().chipBalance(),
        newBalance -> accountSessionManager.patchProfileInBackground(
            () -> accountSessionManager.apiClient().patchMe(
                accountSession().token(), new PatchMeRequest(null, null, newBalance)),
            onProfileUpdated,
            this::showErrorAlert));
  }

  /**
   * Applies avatar changes when the selected avatar differs from the current one.
   *
   * @param newAvatarId selected avatar id, or {@code null} for no change
   * @param onProfileUpdated callback executed after a successful avatar update
   */
  public void applyAvatarSelectionIfChanged(String newAvatarId, Runnable onProfileUpdated) {
    if (!accountSessionManager.isAuthenticated() || newAvatarId == null) {
      return;
    }
    if (!newAvatarId.equals(accountSession().avatarId())) {
      accountSessionManager.patchProfileInBackground(
          () -> accountSessionManager.apiClient().patchMe(
              accountSession().token(), new PatchMeRequest(null, newAvatarId, null)),
          onProfileUpdated,
          this::showErrorAlert);
    }
  }

  /**
   * Opens the cloud saves dialog for authenticated users.
   *
   * @param onPlayPath callback invoked with a normalized path to play
   * @param onAuthoringPath callback invoked with a normalized path to open in authoring
   */
  public void openCloudSavesDialog(Consumer<String> onPlayPath, Consumer<String> onAuthoringPath) {
    if (!accountSessionManager.isAuthenticated()) {
      return;
    }
    CloudSavesDialog.show(
        primaryStage, uiText(), accountSessionManager.apiClient(), accountSession().token(),
        path -> Platform.runLater(
            () -> safeCall(() -> onPlayPath.accept(normalize(path)), "Failed to play cloud game")),
        path -> Platform.runLater(
            () -> safeCall(
                () -> onAuthoringPath.accept(normalize(path)),
                "Failed to open cloud game in authoring")));
  }

  /**
   * Opens the multiplayer join dialog and forwards room credentials when confirmed.
   *
   * @param onJoin callback invoked with {@code (roomId, displayName)}
   */
  public void openJoinMultiplayerRoomDialog(BiConsumer<String, String> onJoin) {
    String defaultName = accountSession().isGuest() ? "" : accountSession().email();
    MultiplayerJoinDialog.show(primaryStage, uiText(), defaultName)
        .ifPresent(req -> onJoin.accept(req.roomId(), req.displayName()));
  }

  /**
   * Opens the multiplayer create dialog and forwards created-room info when confirmed.
   *
   * @param onCreated callback invoked with server-created room metadata
   */
  public void openCreateMultiplayerRoomDialog(
      Consumer<MultiplayerCreateDialog.CreatedRoomInfo> onCreated) {
    String defaultName = accountSession().isGuest() ? "" : accountSession().email();
    MultiplayerCreateDialog.show(
            primaryStage, uiText(), defaultName, accountSessionManager.multiplayerClient())
        .ifPresent(onCreated);
  }

  private void safeCall(Runnable action, String errorMessage) {
    try {
      action.run();
    } catch (RuntimeException ex) {
      LOG.log(Level.WARNING, errorMessage, ex);
    }
  }

  private void showErrorAlert(String message) {
    Alert err = new Alert(Alert.AlertType.ERROR, message != null ? message : "");
    applyDialogCss(err.getDialogPane());
    err.showAndWait();
  }

  private void applyDialogCss(DialogPane pane) {
    if (primaryStage.getScene() != null) {
      pane.getStylesheets().addAll(primaryStage.getScene().getStylesheets());
    }
  }

  private static String normalize(Path path) {
    return path.toAbsolutePath().normalize().toString().replace('\\', '/');
  }

  private ResourceBundle uiText() {
    return accountSessionManager.uiText();
  }

  private AccountSession accountSession() {
    return accountSessionManager.accountSession();
  }
}
