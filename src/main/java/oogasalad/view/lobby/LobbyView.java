package oogasalad.view.lobby;

import java.util.Objects;
import java.util.ResourceBundle;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;
import oogasalad.network.protocol.LobbySnapshot;

/**
 * @author Lydia Jung
 */
public class LobbyView extends VBox {

  private final ResourceBundle uiText;
  private final ListView<String> roster = new ListView<>();
  private final Label subtitle = new Label();
  private final Button startButton = new Button();
  private final Button leaveButton = new Button();

  public LobbyView(ResourceBundle uiText, Runnable onStart, Runnable onLeave) {
    super(16);
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    Objects.requireNonNull(onStart, "onStart");
    Objects.requireNonNull(onLeave, "onLeave");

    Label title = new Label(uiText.getString("lobby.title"));
    title.getStyleClass().add("splash-title");
    subtitle.getStyleClass().add("splash-subtitle");
    roster.setPrefHeight(200);
    roster.setMaxWidth(400);

    startButton.getStyleClass().addAll("action-btn", "btn-active");
    startButton.setText(uiText.getString("lobby.startGame"));
    startButton.setOnAction(e -> onStart.run());
    startButton.setVisible(false);
    startButton.setManaged(false);

    leaveButton.getStyleClass().addAll("action-btn", "btn-place-bet");
    leaveButton.setText(uiText.getString("lobby.leave"));
    leaveButton.setOnAction(e -> onLeave.run());

    setAlignment(Pos.CENTER);
    setPadding(new Insets(24));
    getStyleClass().add("splash-screen");
    getChildren().addAll(title, subtitle, roster, startButton, leaveButton);
  }

  public void refresh(LobbySnapshot snap, String yourPlayerId) {
    String hostId = snap.getHostPlayerId();
    boolean youAreHost = yourPlayerId != null && yourPlayerId.equals(hostId);

    roster.getItems().clear();
    if (snap.getPlayers() != null) {
      for (var e : snap.getPlayers()) {
        String line = e.getPlayerId();
        if (e.isHost()) {
          line += " (" + uiText.getString("lobby.host") + ")";
        }
        if (e.getPlayerId().equals(yourPlayerId)) {
          line += " (" + uiText.getString("lobby.you") + ")";
        }
        roster.getItems().add(line);
      }
    }
    subtitle.setText(uiText.getString("lobby.subtitle"));
    startButton.setVisible(youAreHost);
    startButton.setManaged(youAreHost);
  }
}
