package oogasalad.view.screens;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ResourceBundle;
import oogasalad.net.AccountSession;
import oogasalad.view.screens.AccountProfileScreen;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class AccountProfileScreenTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }

  private static ResourceBundle englishBundle() {
    return ResourceBundle.getBundle("i18n.English");
  }

  private static AccountSession signedInSession() {
    return new AccountSession(
        false, "test-token", 42L, "user@test.edu", "Test User", 500L, "en", "fox");
  }

  private static VBox profileInnerContent(Scene scene) {
    StackPane centerStack = (StackPane) ((BorderPane) scene.getRoot()).getCenter();
    return (VBox) centerStack.getChildren().getFirst();
  }

  private static Button firstDirectChildButtonWithText(VBox inner, String buttonText) {
    for (var child : inner.getChildren()) {
      if (child instanceof Button button && buttonText.equals(button.getText())) {
        return button;
      }
    }
    throw new AssertionError("No direct child button with text: " + buttonText);
  }

  @Test
  void buildScene_SignedInSession_CloudSavesLogoutAndBackRunnablesInvoked() {
    AtomicBoolean cloudSavesOpened = new AtomicBoolean(false);
    AtomicBoolean logoutFired = new AtomicBoolean(false);
    AtomicBoolean backFired = new AtomicBoolean(false);

    AccountProfileScreen screen = new AccountProfileScreen();
    Scene scene =
        screen.buildScene(
            signedInSession(),
            englishBundle(),
            () -> backFired.set(true),
            () -> {},
            () -> cloudSavesOpened.set(true),
            () -> logoutFired.set(true),
            () -> {},
            id -> {},
            800,
            600);

    VBox inner = profileInnerContent(scene);
    HBox signedInActionsRow = (HBox) inner.getChildren().getLast();
    Button cloudSavesButton = (Button) signedInActionsRow.getChildren().get(0);
    Button logoutButton = (Button) signedInActionsRow.getChildren().get(1);
    Button backButton = (Button) signedInActionsRow.getChildren().get(2);

    cloudSavesButton.fire();
    assertTrue(cloudSavesOpened.get());
    logoutButton.fire();
    assertTrue(logoutFired.get());
    backButton.fire();
    assertTrue(backFired.get());
  }

  @Test
  void buildScene_GuestSession_SignInAndBackRunnablesInvoked() {
    AtomicBoolean signInFired = new AtomicBoolean(false);
    AtomicBoolean backFired = new AtomicBoolean(false);

    AccountProfileScreen screen = new AccountProfileScreen();
    Scene scene =
        screen.buildScene(
            AccountSession.guestSession(),
            englishBundle(),
            () -> backFired.set(true),
            () -> signInFired.set(true),
            () -> {},
            () -> {},
            () -> {},
            id -> {},
            800,
            600);

    VBox inner = profileInnerContent(scene);
    ResourceBundle bundle = englishBundle();
    Button signInButton =
        firstDirectChildButtonWithText(inner, bundle.getString("profile.signIn"));
    Button backButton = firstDirectChildButtonWithText(inner, bundle.getString("profile.back"));
    signInButton.fire();
    assertTrue(signInFired.get());
    backButton.fire();
    assertTrue(backFired.get());
  }
}
