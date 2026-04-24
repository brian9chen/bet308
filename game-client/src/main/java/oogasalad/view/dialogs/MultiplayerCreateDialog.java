package oogasalad.view.dialogs;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
import oogasalad.net.ApiException;
import oogasalad.net.GameServerClient;

/**
 * Modal form for creating a new multiplayer room. Handles the async "Request Room" API call
 * inside the dialog so the user sees the room ID before clicking OK.
 *
 * <p>Returns a {@link CreatedRoomInfo} when the user confirms and a room was successfully
 * created, or empty when the user cancels.
 *
 * @author Allen Yao
 */
public final class MultiplayerCreateDialog {

  private static final Logger LOG = Logger.getLogger(MultiplayerCreateDialog.class.getName());

  /** Result returned to the caller after a room is created and the user confirms. */
  public record CreatedRoomInfo(
      String roomId,
      String displayName,
      GameServerClient.CreateRoomResponse serverMeta) {}

  // ---------------------------------------------------------------------------
  // Instance state (one instance per dialog invocation)
  // ---------------------------------------------------------------------------

  private final Stage owner;
  private final ResourceBundle uiText;
  private final GameServerClient multiplayerClient;

  private final ToggleGroup gameGroup = new ToggleGroup();
  private final RadioButton pokerRb;
  private final Spinner<Integer> maxPlayers =
      new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(2, 8, 2));

  private final Spinner<Integer> smallBlind =
      new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 500, 5));
  private final Spinner<Integer> bigBlind =
      new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 1000, 10));
  private final Label smallBlindLabel;
  private final Label bigBlindLabel;

  private final Spinner<Integer> cardsPerPlayer =
      new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 20, 7));
  private final Label cardsPerLabel;

  private final TextField nameField = new TextField();
  private final TextField roomField = new TextField();
  private final AtomicReference<GameServerClient.CreateRoomResponse> createdRoom =
      new AtomicReference<>();

  private MultiplayerCreateDialog(
      Stage owner,
      ResourceBundle uiText,
      String defaultName,
      GameServerClient multiplayerClient) {
    this.owner = owner;
    this.uiText = uiText;
    this.multiplayerClient = multiplayerClient;

    pokerRb = new RadioButton(uiText.getString("multiplayer.game.poker"));
    smallBlindLabel = new Label(uiText.getString("multiplayer.smallBlind"));
    bigBlindLabel = new Label(uiText.getString("multiplayer.bigBlind"));
    cardsPerLabel = new Label(uiText.getString("multiplayer.cardsPerPlayer"));

    if (defaultName != null && !defaultName.isBlank()) {
      nameField.setText(defaultName);
    }
    nameField.setPromptText(uiText.getString("network.poker.namePrompt"));

    roomField.setEditable(false);
    roomField.setPromptText(uiText.getString("multiplayer.roomIdAfterCreate"));
  }

  // ---------------------------------------------------------------------------
  // Public static entry point (callers are unchanged)
  // ---------------------------------------------------------------------------

  /**
   * Displays the dialog and blocks until the user closes it.
   *
   * @param owner             stage that owns this dialog (for modality and CSS)
   * @param uiText            localised strings
   * @param defaultName       pre-filled display name; may be empty
   * @param multiplayerClient API client pointed at the multiplayer server
   * @return a populated {@link CreatedRoomInfo} or empty if the user cancelled or no room
   *         was requested
   */
  public static Optional<CreatedRoomInfo> show(
      Stage owner,
      ResourceBundle uiText,
      String defaultName,
      GameServerClient multiplayerClient) {
    return new MultiplayerCreateDialog(owner, uiText, defaultName, multiplayerClient)
        .buildAndShow();
  }

  // ---------------------------------------------------------------------------
  // Dialog assembly
  // ---------------------------------------------------------------------------

  private Optional<CreatedRoomInfo> buildAndShow() {
    Dialog<ButtonType> dialog = new Dialog<>();
    dialog.setTitle(uiText.getString("multiplayer.createTitle"));
    dialog.initOwner(owner);

    DialogPane pane = dialog.getDialogPane();
    pane.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

    GridPane grid = new GridPane();
    grid.setHgap(10);
    grid.setVgap(10);

    int row = 0;
    row = addGameTypeRow(grid, row);
    row = addMaxPlayersRow(grid, row);
    row = addPokerOptions(grid, row);
    row = addUnoOptions(grid, row);
    wireGameTypeVisibility();
    row = addDisplayNameRow(grid, row);
    addRoomRow(grid, row);

    pane.setContent(grid);
    mirrorCss(pane);

    return resolveResult(dialog.showAndWait());
  }

  // ---------------------------------------------------------------------------
  // Grid row builders — each returns the next available row index
  // ---------------------------------------------------------------------------

  private int addGameTypeRow(GridPane grid, int row) {
    RadioButton unoRb = new RadioButton(uiText.getString("multiplayer.game.uno"));
    pokerRb.setToggleGroup(gameGroup);
    unoRb.setToggleGroup(gameGroup);
    pokerRb.setSelected(true);

    grid.add(new Label(uiText.getString("multiplayer.gameType")), 0, row);
    grid.add(new HBox(16, pokerRb, unoRb), 1, row);
    return row + 1;
  }

  private int addMaxPlayersRow(GridPane grid, int row) {
    grid.add(new Label(uiText.getString("multiplayer.maxPlayers")), 0, row);
    grid.add(maxPlayers, 1, row);
    return row + 1;
  }

  private int addPokerOptions(GridPane grid, int row) {
    grid.add(smallBlindLabel, 0, row);
    grid.add(smallBlind, 1, row);
    row++;
    grid.add(bigBlindLabel, 0, row);
    grid.add(bigBlind, 1, row);
    return row + 1;
  }

  private int addUnoOptions(GridPane grid, int row) {
    grid.add(cardsPerLabel, 0, row);
    grid.add(cardsPerPlayer, 1, row);
    return row + 1;
  }

  private int addDisplayNameRow(GridPane grid, int row) {
    grid.add(new Label(uiText.getString("multiplayer.displayName")), 0, row);
    grid.add(nameField, 1, row);
    return row + 1;
  }

  private void addRoomRow(GridPane grid, int row) {
    grid.add(new Label(uiText.getString("multiplayer.roomIdLabel")), 0, row);
    grid.add(new HBox(8, roomField, buildRequestRoomButton()), 1, row);
  }

  // ---------------------------------------------------------------------------
  // Event wiring
  // ---------------------------------------------------------------------------

  /** Shows/hides poker-only and UNO-only fields depending on the selected game type. */
  private void wireGameTypeVisibility() {
    Runnable refresh = () -> {
      boolean poker = pokerRb.isSelected();
      setPokerOptionsVisible(poker);
      setUnoOptionsVisible(!poker);
    };
    gameGroup.selectedToggleProperty().addListener((o, a, b) -> refresh.run());
    refresh.run();
  }

  private void setPokerOptionsVisible(boolean visible) {
    smallBlindLabel.setVisible(visible);
    smallBlindLabel.setManaged(visible);
    smallBlind.setVisible(visible);
    smallBlind.setManaged(visible);
    bigBlindLabel.setVisible(visible);
    bigBlindLabel.setManaged(visible);
    bigBlind.setVisible(visible);
    bigBlind.setManaged(visible);
  }

  private void setUnoOptionsVisible(boolean visible) {
    cardsPerLabel.setVisible(visible);
    cardsPerLabel.setManaged(visible);
    cardsPerPlayer.setVisible(visible);
    cardsPerPlayer.setManaged(visible);
  }

  // ---------------------------------------------------------------------------
  // Async room creation
  // ---------------------------------------------------------------------------

  private Button buildRequestRoomButton() {
    Button btn = new Button(uiText.getString("multiplayer.requestRoomOnServer"));
    btn.setOnAction(e -> requestRoomAsync(btn));
    return btn;
  }

  private void requestRoomAsync(Button trigger) {
    trigger.setDisable(true);
    String gameType = pokerRb.isSelected() ? "poker" : "uno";
    Map<String, Object> params = buildGameParams(gameType);
    int cap = maxPlayers.getValue();

    CompletableFuture.runAsync(() -> {
      try {
        GameServerClient.CreateRoomResponse res =
            multiplayerClient.createRoom(gameType, cap, params);
        createdRoom.set(res);
        Platform.runLater(() -> {
          roomField.setText(res.roomId());
          trigger.setDisable(false);
        });
      } catch (ApiException ex) {
        LOG.log(Level.WARNING, "Create room failed ({0}): {1}",
            new Object[]{multiplayerClient.baseUrl(), ex.getMessage()});
        Platform.runLater(() -> {
          trigger.setDisable(false);
          showCreateRoomError(
              uiText.getString("network.poker.createRoomFailedDetail")
                  + "\n\n" + multiplayerClient.baseUrl() + "\n\n" + ex.getMessage());
        });
      } catch (RuntimeException ex) {
        LOG.log(Level.WARNING, "Create room failed", ex);
        Platform.runLater(() -> {
          trigger.setDisable(false);
          showCreateRoomError(ex.getMessage() != null ? ex.getMessage() : ex.toString());
        });
      }
    });
  }

  private Map<String, Object> buildGameParams(String gameType) {
    Map<String, Object> params = new LinkedHashMap<>();
    if ("poker".equals(gameType)) {
      params.put("smallBlind", smallBlind.getValue());
      params.put("bigBlind", bigBlind.getValue());
    } else {
      params.put("cardsPerPlayer", cardsPerPlayer.getValue());
    }
    return params;
  }

  private void showCreateRoomError(String message) {
    Alert err = new Alert(Alert.AlertType.ERROR, message);
    err.setHeaderText(uiText.getString("network.poker.createRoomFailed"));
    mirrorCss(err.getDialogPane());
    err.showAndWait();
  }

  // ---------------------------------------------------------------------------
  // Result handling
  // ---------------------------------------------------------------------------

  private Optional<CreatedRoomInfo> resolveResult(Optional<ButtonType> result) {
    if (result.isEmpty() || result.get() != ButtonType.OK) {
      return Optional.empty();
    }
    String name = nameField.getText().trim();
    String room = roomField.getText().trim();
    if (name.isEmpty()) {
      return Optional.empty();
    }
    if (room.isEmpty() || createdRoom.get() == null) {
      showNeedRoomAlert();
      return Optional.empty();
    }
    return Optional.of(new CreatedRoomInfo(room, name, createdRoom.get()));
  }

  private void showNeedRoomAlert() {
    Alert alert = new Alert(Alert.AlertType.INFORMATION,
        uiText.getString("multiplayer.needRoomFirstDetail"));
    alert.setHeaderText(uiText.getString("multiplayer.needRoomFirst"));
    mirrorCss(alert.getDialogPane());
    alert.showAndWait();
  }

  // ---------------------------------------------------------------------------
  // Utility
  // ---------------------------------------------------------------------------

  private void mirrorCss(DialogPane pane) {
    if (owner.getScene() != null) {
      pane.getStylesheets().addAll(owner.getScene().getStylesheets());
    }
  }
}
