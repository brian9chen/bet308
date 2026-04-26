package oogasalad.view.screens;

import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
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
import oogasalad.net.AccountSession;
import oogasalad.net.ApiException;
import oogasalad.net.ApiModels.AuthResponse;
import oogasalad.net.ApiModels.LoginRequest;
import oogasalad.net.ApiModels.RegisterRequest;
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

    Runnable runLogin = () -> startAuthFlow(
        "oogasalad-auth-login",
        () -> client.login(new LoginRequest(email.getText().trim(), password.getText())),
        status, loginBtn, registerBtn, guestBtn, onAuthenticated);

    Runnable runRegister = () -> startAuthFlow(
        "oogasalad-auth-register",
        () -> {
          String addr = email.getText().trim();
          return client.register(new RegisterRequest(addr, deriveDisplayName(addr), password.getText()));
        },
        status, loginBtn, registerBtn, guestBtn, onAuthenticated);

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

  /**
   * Runs an auth call ({@code login} or {@code register}) on a background thread, then fetches the
   * profile and dispatches the resulting session. Buttons are disabled for the duration so the
   * user cannot stack overlapping requests.
   */
  private void startAuthFlow(
      String threadName,
      Supplier<AuthResponse> authCall,
      Label status,
      Button loginBtn,
      Button registerBtn,
      Button guestBtn,
      BiConsumer<AccountSession, GameServerClient> onAuthenticated) {
    status.setText("");
    Task<AccountSession> task = new Task<>() {
      @Override
      protected AccountSession call() {
        AuthResponse auth = authCall.get();
        return AccountSession.fromAuthAndProfile(auth, client.getMe(auth.token()));
      }
    };
    setAuthButtonsDisabled(true, loginBtn, registerBtn, guestBtn);
    task.setOnSucceeded(ev -> {
      setAuthButtonsDisabled(false, loginBtn, registerBtn, guestBtn);
      onAuthenticated.accept(task.getValue(), client);
    });
    task.setOnFailed(ev -> {
      setAuthButtonsDisabled(false, loginBtn, registerBtn, guestBtn);
      status.setText(failureMessage(task.getException()));
    });
    new Thread(task, threadName).start();
  }

  private static void setAuthButtonsDisabled(boolean disabled, Button... buttons) {
    for (Button b : buttons) {
      b.setDisable(disabled);
    }
  }

  private static String failureMessage(Throwable t) {
    if (t instanceof ApiException ae) {
      return ae.getMessage();
    }
    return t != null ? t.getMessage() : "unknown error";
  }

  /**
   * Display name is not collected in the UI; the server requires a non-blank value, so derive one
   * from the local part of the email address.
   */
  private static String deriveDisplayName(String email) {
    int at = email.indexOf('@');
    return at > 0 ? email.substring(0, at) : email;
  }
}
