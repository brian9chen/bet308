package oogasalad.view.play;

import java.util.Optional;
import java.util.ResourceBundle;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.authoring.profile.TableLayout;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.runtime.GameState;
import oogasalad.net.RemoteGameplaySession;
import oogasalad.view.ViewConstants;
import oogasalad.view.board.AuthoredTableView;
import oogasalad.view.board.GameStateRefreshable;

/**
 * Builds and refreshes table-region UI for local and network gameplay scenes. The seat layout is
 * driven entirely by {@link GameMeta#tableLayout()} on the loaded {@link GameDefinition}; no
 * filename or game-name sniffing happens here.
 *
 * @author Allen Yao
 * @author Andrew Li
 */
final class GameTableViewCoordinator {

  private static final int ROOM_ID_FIELD_WIDTH = 280;
  private static final int LOBBY_BAR_HGAP = 12;
  private static final int LOBBY_BAR_PAD_V = 8;
  private static final int LOBBY_BAR_PAD_H = 12;

  private final GameplaySession session;
  private final ResourceBundle uiText;
  private final String playerHint;

  GameTableViewCoordinator(GameplaySession session, ResourceBundle uiText, String playerHint) {
    this.session = session;
    this.uiText = uiText;
    this.playerHint = playerHint;
  }

  Pane createLocalTableView() {
    return AuthoredTableView.forLayout(
        layoutFor(session.gameState()),
        session.gameState(),
        ViewConstants.CARD_WIDTH,
        uiText,
        playerHint);
  }

  StackPane buildNetworkTableHolder() {
    StackPane holder = new StackPane();
    Label waitLabel = new Label(uiText.getString("multiplayer.waitingInLobby"));
    waitLabel.getStyleClass().add("splash-subtitle");
    holder.getChildren().add(waitLabel);
    return holder;
  }

  HBox buildLobbyBar(String roomId, RemoteGameplaySession remoteSession) {
    Label statusLabel = new Label(uiText.getString("multiplayer.connecting"));
    statusLabel.getStyleClass().add("splash-subtitle");
    remoteSession.addLobbyListener(lobby -> statusLabel.setText(
        String.format(uiText.getString("multiplayer.lobbyStatus"),
            lobby.get("currentPlayers").getAsInt(),
            lobby.get("maxPlayers").getAsInt())));

    TextField roomIdField = new TextField(roomId);
    roomIdField.setEditable(false);
    roomIdField.setPrefWidth(ROOM_ID_FIELD_WIDTH);
    roomIdField.getStyleClass().add("lobby-room-id-field");

    Label roomIdCaption = new Label(uiText.getString("multiplayer.roomIdLabel"));
    roomIdCaption.getStyleClass().add("lobby-room-id-caption");

    HBox bar = new HBox(LOBBY_BAR_HGAP,
        roomIdCaption,
        roomIdField,
        buildCopyRoomIdButton(roomId),
        statusLabel);
    bar.getStyleClass().add("multiplayer-lobby-bar");
    bar.setAlignment(Pos.CENTER_LEFT);
    bar.setPadding(new Insets(LOBBY_BAR_PAD_V, LOBBY_BAR_PAD_H, LOBBY_BAR_PAD_V, LOBBY_BAR_PAD_H));
    return bar;
  }

  void updateTableForState(Node tableRegion, GameState gs, String seatId) {
    if (tableRegion instanceof StackPane sp && session instanceof RemoteGameplaySession) {
      populateNetworkTableHolder(sp, gs, seatId);
    } else {
      findRefreshable(tableRegion).ifPresent(v -> v.refresh(gs));
    }
  }

  private void populateNetworkTableHolder(StackPane holder, GameState gs, String seatId) {
    boolean hasTable = holder.getChildren().stream()
        .anyMatch(n -> n instanceof GameStateRefreshable);
    if (hasTable) {
      findRefreshable(holder).ifPresent(v -> v.refresh(gs));
    } else {
      holder.getChildren().setAll(
          AuthoredTableView.forLayout(
              layoutFor(gs), gs, ViewConstants.CARD_WIDTH, uiText, seatId));
    }
  }

  private static TableLayout layoutFor(GameState gs) {
    GameMeta meta = gs.definition().meta();
    return meta != null ? meta.tableLayout() : TableLayout.ROWS;
  }

  private static Optional<GameStateRefreshable> findRefreshable(Node node) {
    if (node instanceof GameStateRefreshable r) {
      return Optional.of(r);
    }
    if (node instanceof Pane pane) {
      return pane.getChildren().stream()
          .filter(n -> n instanceof GameStateRefreshable)
          .map(n -> (GameStateRefreshable) n)
          .findFirst();
    }
    return Optional.empty();
  }

  private Button buildCopyRoomIdButton(String roomId) {
    Button btn = new Button(uiText.getString("multiplayer.copyRoomId"));
    btn.setOnAction(e -> {
      ClipboardContent content = new ClipboardContent();
      content.putString(roomId);
      Clipboard.getSystemClipboard().setContent(content);
    });
    return btn;
  }
}
