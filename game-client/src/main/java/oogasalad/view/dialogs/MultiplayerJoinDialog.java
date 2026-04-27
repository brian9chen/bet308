package oogasalad.view.dialogs;

import java.util.Optional;
import java.util.ResourceBundle;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Stage;

/**
 * Modal form that collects a room ID and display name for joining a multiplayer game.
 *
 * <p>Returns a {@link JoinRoomRequest} when the user confirms, or empty when they cancel.
 *
 * @author Allen Yao
 */
public final class MultiplayerJoinDialog {

  static final String ROOM_FIELD_ID = "multiplayer-join-room-id";
  static final String NAME_FIELD_ID = "multiplayer-join-display-name";

  /** Input collected from the user. */
  public record JoinRoomRequest(String roomId, String displayName) {}

  private MultiplayerJoinDialog() {}

  /**
   * Displays the dialog and blocks until the user closes it.
   *
   * @param owner      stage that owns this dialog (for modality and CSS)
   * @param uiText     localised strings
   * @param defaultName pre-filled display name (e.g. from signed-in account); may be empty
   * @return a populated {@link JoinRoomRequest} or empty if the user cancelled
   */
  public static Optional<JoinRoomRequest> show(
      Stage owner, ResourceBundle uiText, String defaultName) {
    Dialog<ButtonType> dialog = new Dialog<>();
    dialog.setTitle(uiText.getString("multiplayer.joinTitle"));
    dialog.initOwner(owner);

    DialogPane pane = dialog.getDialogPane();
    pane.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

    GridPane grid = new GridPane();
    grid.setHgap(10);
    grid.setVgap(10);

    TextField roomField = new TextField();
    roomField.setId(ROOM_FIELD_ID);
    roomField.setPromptText(uiText.getString("multiplayer.joinRoomIdPrompt"));

    TextField nameField = new TextField();
    nameField.setId(NAME_FIELD_ID);
    if (defaultName != null && !defaultName.isBlank()) {
      nameField.setText(defaultName);
    }
    nameField.setPromptText(uiText.getString("network.poker.namePrompt"));

    grid.add(new Label(uiText.getString("multiplayer.joinRoomIdPrompt")), 0, 0);
    grid.add(roomField, 1, 0);
    grid.add(new Label(uiText.getString("network.poker.namePrompt")), 0, 1);
    grid.add(nameField, 1, 1);
    pane.setContent(grid);

    mirrorCss(owner, pane);
    Optional<ButtonType> result = dialog.showAndWait();

    if (result.isPresent() && result.get() == ButtonType.OK) {
      String room = roomField.getText().trim();
      String name = nameField.getText().trim();
      if (!room.isEmpty() && !name.isEmpty()) {
        return Optional.of(new JoinRoomRequest(room, name));
      }
    }
    return Optional.empty();
  }

  private static void mirrorCss(Stage owner, DialogPane pane) {
    if (owner.getScene() != null) {
      pane.getStylesheets().addAll(owner.getScene().getStylesheets());
    }
  }
}
