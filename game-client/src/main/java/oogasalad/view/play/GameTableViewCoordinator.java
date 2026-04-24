package oogasalad.view.play;

import java.util.Locale;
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
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.runtime.GameState;
import oogasalad.net.RemoteGameplaySession;
import oogasalad.view.board.AuthoredTableView;
import oogasalad.view.board.GameStateRefreshable;
import oogasalad.view.board.PokerTableView;

/**
 * Builds and refreshes table-region UI for local and network gameplay scenes.
 *
 * @author Allen Yao
 */
final class GameTableViewCoordinator {

  private static final double CARD_WIDTH = 72;

  private final GameplaySession session;
  private final ResourceBundle uiText;
  private final String playerHint;

  GameTableViewCoordinator(GameplaySession session, ResourceBundle uiText, String playerHint) {
    this.session = session;
    this.uiText = uiText;
    this.playerHint = playerHint;
  }

  Pane createLocalTableView(String pathHint) {
    if (isPokerLayout(pathHint)) {
      return new PokerTableView(session.gameState(), CARD_WIDTH, uiText, playerHint);
    }
    return new AuthoredTableView(session.gameState(), CARD_WIDTH, playerHint);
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
    roomIdField.setPrefWidth(280);

    HBox bar = new HBox(12,
        new Label(uiText.getString("multiplayer.roomIdLabel")),
        roomIdField,
        buildCopyRoomIdButton(roomId),
        statusLabel);
    bar.setAlignment(Pos.CENTER_LEFT);
    bar.setPadding(new Insets(8, 12, 8, 12));
    return bar;
  }

  void updateTableForState(Node tableRegion, GameState gs, String seatId) {
    if (tableRegion instanceof StackPane sp && session instanceof RemoteGameplaySession r) {
      populateNetworkTableHolder(sp, gs, seatId, r.gameType());
    } else {
      findRefreshable(tableRegion).ifPresent(v -> v.refresh(gs));
    }
  }

  private static boolean isPokerLayout(String path) {
    if (path == null || path.isBlank()) {
      return false;
    }
    String name = java.nio.file.Path.of(path).getFileName().toString().toLowerCase(Locale.ROOT);
    return name.endsWith(".json") && name.startsWith("poker");
  }

  private void populateNetworkTableHolder(
      StackPane holder, GameState gs, String seatId, String gameType) {
    boolean hasTable = holder.getChildren().stream()
        .anyMatch(n -> n instanceof GameStateRefreshable);
    if (hasTable) {
      findRefreshable(holder).ifPresent(v -> v.refresh(gs));
    } else {
      holder.getChildren().setAll(createNetworkTableView(gs, seatId, gameType));
    }
  }

  private Node createNetworkTableView(GameState gs, String seatId, String gameType) {
    return "poker".equals(gameType)
        ? new PokerTableView(gs, CARD_WIDTH, uiText, seatId)
        : new AuthoredTableView(gs, CARD_WIDTH, seatId);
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
