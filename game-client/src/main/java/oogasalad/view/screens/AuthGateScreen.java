package oogasalad.view.screens;

import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.BiConsumer;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import oogasalad.net.ApiException;
import oogasalad.net.ApiModels.LoginRequest;
import oogasalad.net.ApiModels.RegisterRequest;
import oogasalad.net.AccountSession;
import oogasalad.net.GameServerClient;

/**
 * First screen: register, login, or continue as a guest. Uses {@link GameServerClient} on a
 * background {@link Task} so the UI thread stays responsive. The server URL is resolved from
 * environment / system properties via {@link GameServerClient#fromSettings()} — it is not
 * exposed in the UI.
 *
 * @author Andrew Li
 */
public final class AuthGateScreen {

  private final ResourceBundle uiText;
  private final GameServerClient client;

  public AuthGateScreen(ResourceBundle uiText, GameServerClient client) {
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.client = Objects.requireNonNull(client, "client");
  }

  public Scene buildScene(
      BiConsumer<AccountSession, GameServerClient> onAuthenticated,
      Runnable onGuest,
      double width,
      double height) {
    Objects.requireNonNull(onAuthenticated, "onAuthenticated");
    Objects.requireNonNull(onGuest, "onGuest");

    TextField email = new TextField();
    email.setPromptText(uiText.getString("auth.emailPrompt"));
    email.getStyleClass().add("auth-gate-field");
    PasswordField password = new PasswordField();
    password.setPromptText(uiText.getString("auth.passwordPrompt"));
    password.getStyleClass().add("auth-gate-field");

    Label status = new Label();
    status.setWrapText(true);
    status.setAlignment(Pos.CENTER);
    status.getStyleClass().addAll("splash-subtitle", "auth-gate-status");

    Button loginBtn = new Button(uiText.getString("auth.login"));
    loginBtn.getStyleClass().addAll("action-btn", "btn-active");
    Button registerBtn = new Button(uiText.getString("auth.register"));
    registerBtn.getStyleClass().addAll("action-btn", "btn-active");
    Button guestBtn = new Button(uiText.getString("auth.playAsGuest"));
    guestBtn.getStyleClass().add("action-btn");

    Runnable runLogin = () -> {
      status.setText("");
      Task<AccountSession> task = new Task<>() {
        @Override
        protected AccountSession call() {
          var auth = client.login(new LoginRequest(email.getText().trim(), password.getText()));
          var me = client.getMe(auth.token());
          return AccountSession.fromAuthAndProfile(auth, me);
        }
      };
      wireAuthTask(task, status, loginBtn, registerBtn, guestBtn, client, onAuthenticated);
      new Thread(task, "oogasalad-auth-login").start();
    };

    Runnable runRegister = () -> {
      status.setText("");
      Task<AccountSession> task = new Task<>() {
        @Override
        protected AccountSession call() {
          String e = email.getText().trim();
          // Display name is no longer collected in the UI; derive it from the email so the
          // server's non-blank constraint is satisfied without an extra form field.
          String derivedName = e.contains("@") ? e.substring(0, e.indexOf('@')) : e;
          var auth = client.register(new RegisterRequest(e, derivedName, password.getText()));
          var me = client.getMe(auth.token());
          return AccountSession.fromAuthAndProfile(auth, me);
        }
      };
      wireAuthTask(task, status, loginBtn, registerBtn, guestBtn, client, onAuthenticated);
      new Thread(task, "oogasalad-auth-register").start();
    };

    loginBtn.setOnAction(e -> runLogin.run());
    registerBtn.setOnAction(e -> runRegister.run());
    guestBtn.setOnAction(e -> onGuest.run());

    HBox buttons = new HBox(12, loginBtn, registerBtn, guestBtn);
    buttons.setAlignment(Pos.CENTER);
    /* Otherwise the HBox grows to full window width and drives fields to match. */
    buttons.setMaxWidth(Region.USE_PREF_SIZE);

    email.prefWidthProperty().bind(buttons.widthProperty());
    email.maxWidthProperty().bind(buttons.widthProperty());
    password.prefWidthProperty().bind(buttons.widthProperty());
    password.maxWidthProperty().bind(buttons.widthProperty());

    VBox fields = new VBox(12, email, password);
    fields.setAlignment(Pos.CENTER);
    fields.maxWidthProperty().bind(buttons.widthProperty());

    status.maxWidthProperty().bind(buttons.widthProperty());
    status.setTextAlignment(TextAlignment.CENTER);

    VBox centerBlock = new VBox(16, fields, buttons, status);
    centerBlock.setAlignment(Pos.CENTER);
    centerBlock.setMaxWidth(Region.USE_PREF_SIZE);

    BorderPane root = new BorderPane();
    root.setCenter(centerBlock);
    BorderPane.setAlignment(centerBlock, Pos.CENTER);
    /* Push the block below vertical center (photo-weighted layout). */
    BorderPane.setMargin(centerBlock, new Insets(320, 0, 48, 0));
    root.setPadding(new Insets(32));
    root.getStyleClass().addAll("splash-screen", "auth-gate-screen");
    return new Scene(root, width, height);
  }

  private void wireAuthTask(
      Task<AccountSession> task,
      Label status,
      Button loginBtn,
      Button registerBtn,
      Button guestBtn,
      GameServerClient usedClient,
      BiConsumer<AccountSession, GameServerClient> onAuthenticated) {
    loginBtn.setDisable(true);
    registerBtn.setDisable(true);
    guestBtn.setDisable(true);
    task.setOnSucceeded(ev -> {
      loginBtn.setDisable(false);
      registerBtn.setDisable(false);
      guestBtn.setDisable(false);
      onAuthenticated.accept(task.getValue(), usedClient);
    });
    task.setOnFailed(ev -> {
      loginBtn.setDisable(false);
      registerBtn.setDisable(false);
      guestBtn.setDisable(false);
      Throwable t = task.getException();
      String msg = t instanceof ApiException ae ? ae.getMessage()
          : (t != null ? t.getMessage() : "unknown error");
      status.setText(msg);
    });
  }
}
