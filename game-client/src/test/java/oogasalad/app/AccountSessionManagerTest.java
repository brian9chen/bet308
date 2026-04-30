package oogasalad.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.net.InetSocketAddress;
import java.util.Properties;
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
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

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
  @ResourceLock(Resources.SYSTEM_PROPERTIES)
  void setThemeId_authenticated_persistsThemeSelectionToSessionStore(@TempDir Path dir)
      throws IOException {
    String originalHome = System.getProperty("user.home");
    System.setProperty("user.home", dir.toString());
    try {
      AccountSessionManager mgr = new AccountSessionManager("i18n.English");
      mgr.onLoginSuccess(
          new AccountSession(false, "tok", 1L, "u@test.edu", "U", 100L, "en", "avatar1"),
          offlineClient());

      mgr.setThemeId("emerald-felt");

      Properties props = loadSessionPropertiesFrom(dir);
      assertEquals("emerald-felt", props.getProperty("themeId"));
    } finally {
      restoreUserHome(originalHome);
    }
  }

  @Test
  @ResourceLock(Resources.SYSTEM_PROPERTIES)
  void tryRestoreSession_withPersistedTheme_restoresThemeSelection(@TempDir Path dir)
      throws Exception {
    String originalHome = System.getProperty("user.home");
    System.setProperty("user.home", dir.toString());
    HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
    server.createContext("/me", ex -> {
      String body =
          "{\"userId\":7,\"email\":\"u@test.edu\",\"displayName\":\"U\",\"language\":\"es\","
              + "\"avatarId\":\"avatar1\",\"chipBalance\":250}";
      byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
      ex.getResponseHeaders().add("Content-Type", "application/json");
      ex.sendResponseHeaders(200, bytes.length);
      try (OutputStream os = ex.getResponseBody()) {
        os.write(bytes);
      }
    });
    server.start();
    try {
      saveSessionProperties(
          dir,
          "tok",
          "http://127.0.0.1:" + server.getAddress().getPort(),
          "emerald-felt");

      AccountSessionManager mgr = new AccountSessionManager("i18n.English");
      assertTrue(mgr.tryRestoreSession());
      assertEquals("i18n.Spanish", mgr.uiText().getBaseBundleName());
      assertEquals("emerald-felt", mgr.themeId());
    } finally {
      server.stop(0);
      restoreUserHome(originalHome);
    }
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

  private static Properties loadSessionPropertiesFrom(Path userHome) throws IOException {
    Path file = userHome.resolve(".oogasalad").resolve("session.properties");
    Properties props = new Properties();
    try (Reader reader = Files.newBufferedReader(file)) {
      props.load(reader);
    }
    return props;
  }

  private static void saveSessionProperties(
      Path userHome, String token, String baseUrl, String themeId) throws IOException {
    Path file = userHome.resolve(".oogasalad").resolve("session.properties");
    Files.createDirectories(file.getParent());
    Properties props = new Properties();
    props.setProperty("token", token);
    props.setProperty("baseUrl", baseUrl);
    props.setProperty("themeId", themeId);
    try (var writer = Files.newBufferedWriter(file)) {
      props.store(writer, "test session");
    }
  }

  private static void restoreUserHome(String originalHome) {
    if (originalHome == null) {
      System.clearProperty("user.home");
    } else {
      System.setProperty("user.home", originalHome);
    }
  }
}
