package oogasalad.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import oogasalad.net.AccountSession;
import oogasalad.net.ApiModels.MeResponse;
import oogasalad.net.GameServerClient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class AccountSessionManagerTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }

  private static void runOnFxThread(Runnable action) {
    if (Platform.isFxApplicationThread()) {
      action.run();
      return;
    }
    CompletableFuture<Void> done = new CompletableFuture<>();
    Platform.runLater(
        () -> {
          try {
            action.run();
            done.complete(null);
          } catch (Throwable t) {
            done.completeExceptionally(t);
          }
        });
    done.join();
  }

  /** Unbound local port; used only for baseUrl persistence, not contacted in these tests. */
  private static GameServerClient offlineClient() {
    return new GameServerClient("http://127.0.0.1:9");
  }

  @Test
  void guest_isNotAuthenticated() {
    AccountSessionManager mgr = new AccountSessionManager("i18n.English");
    assertTrue(mgr.accountSession().isGuest());
    assertFalse(mgr.isAuthenticated());
  }

  @Test
  void tryRestoreSession_freshManager_withoutStoredToken_returnsFalse() {
    AccountSessionManager mgr = new AccountSessionManager("i18n.English");
    assertFalse(mgr.tryRestoreSession());
    assertTrue(mgr.accountSession().isGuest());
  }

  @Test
  void setLanguageBundle_guest_updatesUiTextOnly() {
    AccountSessionManager mgr = new AccountSessionManager("i18n.English");
    mgr.setLanguageBundle("i18n.Spanish");
    assertEquals("i18n.Spanish", mgr.uiText().getBaseBundleName());
  }

  @Test
  void refreshProfileFromServer_guest_isNoOp() {
    AccountSessionManager mgr = new AccountSessionManager("i18n.English");
    mgr.refreshProfileFromServer();
    assertTrue(mgr.accountSession().isGuest());
  }

  @Test
  void onLoginSuccess_setsSessionAndMarksAuthenticated() {
    AccountSessionManager mgr = new AccountSessionManager("i18n.English");
    GameServerClient client = offlineClient();
    AccountSession auth =
        new AccountSession(false, "tok", 7L, "u@test.edu", "U", 100L, "en", "avatar1");
    mgr.onLoginSuccess(auth, client);
    assertTrue(mgr.isAuthenticated());
    assertEquals("tok", mgr.accountSession().token());
    assertEquals(7L, mgr.accountSession().userId());
    assertEquals("avatar1", mgr.accountSession().avatarId());
    assertEquals(client, mgr.apiClient());
  }

  @Test
  void logoutToGuest_clearsAuthenticatedState() {
    AccountSessionManager mgr = new AccountSessionManager("i18n.English");
    mgr.onLoginSuccess(
        new AccountSession(false, "t", 1L, "e", "d", 0L, "en", "a"), offlineClient());
    mgr.setLanguageBundle("i18n.Spanish");
    mgr.logoutToGuest("i18n.English");
    assertFalse(mgr.isAuthenticated());
    assertTrue(mgr.accountSession().isGuest());
    assertEquals("i18n.English", mgr.uiText().getBaseBundleName());
  }

  @Test
  void patchProfileInBackground_success_updatesProfileOnFxThread() throws Exception {
    AccountSessionManager mgr = new AccountSessionManager("i18n.English");
    mgr.onLoginSuccess(
        new AccountSession(false, "tok", 1L, "e", "d", 10L, "en", "old"), offlineClient());

    MeResponse updated = new MeResponse(1L, "e", "d", "en", "newAv", 10L);
    CountDownLatch done = new CountDownLatch(1);
    mgr.patchProfileInBackground(() -> updated, done::countDown, msg -> {});

    assertTrue(done.await(10, TimeUnit.SECONDS));
    AtomicReference<String> avatar = new AtomicReference<>();
    runOnFxThread(() -> avatar.set(mgr.accountSession().avatarId()));
    assertEquals("newAv", avatar.get());
  }

  @Test
  void syncChipsInBackground_whenPatchFails_stillRunsCompleteOnFxThread() throws Exception {
    AccountSessionManager mgr = new AccountSessionManager("i18n.English");
    mgr.onLoginSuccess(
        new AccountSession(false, "tok", 1L, "e", "d", 50L, "en", "a"), offlineClient());

    CountDownLatch done = new CountDownLatch(1);
    mgr.syncChipsInBackground(-5L, done::countDown);

    assertTrue(done.await(15, TimeUnit.SECONDS));
    AtomicReference<Long> balance = new AtomicReference<>();
    runOnFxThread(() -> balance.set(mgr.accountSession().chipBalance()));
    assertEquals(50L, balance.get());
  }

  @Test
  void multiplayerClient_isNonNull() {
    AccountSessionManager mgr = new AccountSessionManager("i18n.English");
    assertNotNull(mgr.multiplayerClient());
  }
}
