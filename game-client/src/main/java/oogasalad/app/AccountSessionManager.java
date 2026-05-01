package oogasalad.app;

import java.io.IOException;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.application.Platform;
import oogasalad.net.AccountSession;
import oogasalad.net.ApiException;
import oogasalad.net.ApiModels.MeResponse;
import oogasalad.net.ApiModels.PatchMeRequest;
import oogasalad.net.ClientSettings;
import oogasalad.net.GameServerClient;
import oogasalad.net.LanguageCodes;
import oogasalad.net.SessionStore;
import oogasalad.view.SceneTheme;

/**
 * Owns account/session lifecycle, persistence, and profile synchronization for the client app.
 *
 * @author Allen Yao
 */
public class AccountSessionManager {

  private static final Logger LOG = Logger.getLogger(AccountSessionManager.class.getName());

  private final SessionStore sessionStore = new SessionStore();

  private GameServerClient apiClient = GameServerClient.fromSettings();
  /** Dedicated client for {@code POST /rooms} — may point at a different host than auth. */
  private final GameServerClient multiplayerClient =
      new GameServerClient(ClientSettings.multiplayerBaseUrl());
  private AccountSession accountSession = AccountSession.guestSession();
  private ResourceBundle uiText;
  private String themeId = SceneTheme.defaultThemeId();

  record WindowBootstrap(
      AccountSession accountSession, String uiBundleName, String apiBaseUrl, String themeId) {

    WindowBootstrap {
      Objects.requireNonNull(accountSession, "accountSession");
      Objects.requireNonNull(uiBundleName, "uiBundleName");
      Objects.requireNonNull(apiBaseUrl, "apiBaseUrl");
      Objects.requireNonNull(themeId, "themeId");
    }
  }

  /**
   * Creates the account-session manager with a default UI language bundle.
   *
   * @param defaultBundleName i18n bundle name (for example {@code "i18n.English"})
   */
  public AccountSessionManager(String defaultBundleName) {
    uiText = ResourceBundle.getBundle(defaultBundleName);
    loadThemeFromStoreIfPresent();
  }

  /** Returns the active UI text bundle used by screens and dialogs. */
  public ResourceBundle uiText() {
    return uiText;
  }

  /** Returns the current account session (guest or authenticated). */
  public AccountSession accountSession() {
    return accountSession;
  }

  /** Returns the HTTP client used for auth/profile/game APIs. */
  public GameServerClient apiClient() {
    return apiClient;
  }

  /** Returns the HTTP client used for multiplayer room creation APIs. */
  public GameServerClient multiplayerClient() {
    return multiplayerClient;
  }

  /** Returns the active application theme id. */
  public String themeId() {
    return themeId;
  }

  /**
   * Indicates whether the current session is an authenticated user.
   *
   * @return {@code true} when the user is signed in with a token
   */
  public boolean isAuthenticated() {
    return !accountSession.isGuest() && accountSession.token() != null;
  }

  /**
   * Attempts to load a saved token and auto-resume the account session.
   *
   * @return {@code true} when a valid session was restored
   */
  public boolean tryRestoreSession() {
    try {
      loadApiClientFromStore();
      String tok = sessionStore.loadToken();
      if (tok == null || tok.isBlank()) {
        return false;
      }
      MeResponse me = apiClient.getMe(tok);
      accountSession = new AccountSession(
          false, tok, me.userId(), me.email(), me.displayName(),
          me.chipBalance(), me.language(), me.avatarId());
      applyAccountLanguage();
      return true;
    } catch (IOException e) {
      LOG.log(Level.FINE, "No saved session or could not read store: " + e.getMessage());
    } catch (ApiException e) {
      LOG.log(Level.FINE, "Saved token invalid; showing sign-in: " + e.getMessage());
      clearSessionStoreSilently();
    }
    return false;
  }

  /**
   * Applies a successful login result and persists the session token for auto-restore.
   *
   * @param auth authenticated session returned by the auth flow
   * @param client API client configured by the auth flow
   */
  public void onLoginSuccess(AccountSession auth, GameServerClient client) {
    accountSession = auth;
    apiClient = client;
    try {
      sessionStore.saveToken(auth.token(), client.baseUrl());
    } catch (IOException e) {
      LOG.log(Level.WARNING, "Could not persist session token", e);
    }
    applyAccountLanguage();
  }

  /**
   * Clears local persisted auth state and switches to a guest session.
   *
   * @param defaultBundleName bundle to reset UI language to after logout
   */
  public void logoutToGuest(String defaultBundleName) {
    clearSessionStoreSilently();
    accountSession = AccountSession.guestSession();
    apiClient = GameServerClient.fromSettings();
    uiText = ResourceBundle.getBundle(defaultBundleName);
  }

  /**
   * Refreshes profile data from the server for authenticated users.
   *
   * <p>If refresh fails, this manager falls back to a guest session and clears persisted token
   * state.
   */
  public void refreshProfileFromServer() {
    if (!isAuthenticated()) {
      return;
    }
    try {
      MeResponse me = apiClient.getMe(accountSession.token());
      accountSession = accountSession.withProfile(me);
      applyAccountLanguage();
    } catch (ApiException ex) {
      LOG.log(Level.INFO, "Profile refresh failed; staying signed out: " + ex.getMessage());
      accountSession = AccountSession.guestSession();
      clearSessionStoreSilently();
    }
  }

  /**
   * Sets the local UI language bundle and asynchronously syncs language to server when signed in.
   *
   * @param bundleName i18n bundle name to apply
   */
  public void setLanguageBundle(String bundleName) {
    uiText = ResourceBundle.getBundle(bundleName);
    if (isAuthenticated()) {
      syncLanguageToServer(bundleName);
    }
  }

  /** Sets the active application theme for future scene presentations. */
  public void setThemeId(String themeId) {
    this.themeId = SceneTheme.normalizeThemeId(themeId);
    persistThemePreferenceSilently();
  }

  /**
   * Runs a profile patch asynchronously and updates local account state on success.
   *
   * @param patchCall supplier that executes a profile patch request
   * @param onSuccess callback executed on the FX thread after successful patch
   * @param onError callback executed on the FX thread with an error message
   */
  public void patchProfileInBackground(
      Supplier<MeResponse> patchCall, Runnable onSuccess, Consumer<String> onError) {
    CompletableFuture.runAsync(() -> {
      try {
        MeResponse me = patchCall.get();
        Platform.runLater(() -> {
          accountSession = accountSession.withProfile(me);
          onSuccess.run();
        });
      } catch (ApiException ex) {
        Platform.runLater(() -> onError.accept(ex.getMessage()));
      }
    });
  }

  /**
   * Synchronizes the user's chip balance to the server asynchronously.
   *
   * @param balance final balance to persist (negative values are clamped to zero)
   * @param onComplete callback executed on the FX thread after success or failure
   */
  public void syncChipsInBackground(long balance, Runnable onComplete) {
    long clampedBalance = Math.max(0L, balance);
    CompletableFuture.runAsync(() -> {
      try {
        MeResponse me = apiClient.patchMe(
            accountSession.token(), new PatchMeRequest(null, null, clampedBalance));
        Platform.runLater(() -> {
          accountSession = accountSession.withProfile(me);
          onComplete.run();
        });
      } catch (ApiException ex) {
        LOG.log(Level.FINE, "Could not sync chips: " + ex.getMessage());
        Platform.runLater(onComplete);
      }
    });
  }

  /**
   * Captures the current account and UI state so another top-level window can mirror this window.
   */
  WindowBootstrap snapshotForNewWindow() {
    return new WindowBootstrap(
        accountSession, uiText.getBaseBundleName(), apiClient.baseUrl(), themeId);
  }

  /**
   * Applies account and UI state copied from another app window.
   *
   * @param bootstrap snapshot produced by {@link #snapshotForNewWindow()}
   */
  void applyWindowBootstrap(WindowBootstrap bootstrap) {
    Objects.requireNonNull(bootstrap, "bootstrap");
    accountSession = bootstrap.accountSession();
    uiText = ResourceBundle.getBundle(bootstrap.uiBundleName());
    apiClient = new GameServerClient(bootstrap.apiBaseUrl());
    themeId = SceneTheme.normalizeThemeId(bootstrap.themeId());
  }

  private void applyAccountLanguage() {
    if (accountSession.isGuest()) {
      return;
    }
    String bundle = LanguageCodes.bundleNameForCode(accountSession.languageCode());
    if (!bundle.equals(uiText.getBaseBundleName())) {
      uiText = ResourceBundle.getBundle(bundle);
    }
  }

  private void syncLanguageToServer(String bundleName) {
    String code = LanguageCodes.fromBundleName(bundleName);
    CompletableFuture.runAsync(() -> {
      try {
        MeResponse me = apiClient.patchMe(
            accountSession.token(), new PatchMeRequest(code, null, null));
        Platform.runLater(() -> accountSession = accountSession.withProfile(me));
      } catch (ApiException ex) {
        LOG.log(Level.FINE, "Could not sync language to server: " + ex.getMessage());
      }
    });
  }

  private void loadApiClientFromStore() throws IOException {
    String savedUrl = sessionStore.loadSavedBaseUrlOrNull();
    apiClient = (savedUrl != null && !savedUrl.isBlank())
        ? new GameServerClient(savedUrl)
        : GameServerClient.fromSettings();
  }

  private void clearSessionStoreSilently() {
    try {
      sessionStore.clear();
      persistThemePreferenceSilently();
    } catch (IOException ignored) {
    }
  }

  private void loadThemeFromStoreIfPresent() {
    try {
      String savedTheme = sessionStore.loadSavedThemeIdOrNull();
      if (savedTheme != null && !savedTheme.isBlank()) {
        themeId = SceneTheme.normalizeThemeId(savedTheme);
      }
    } catch (IOException e) {
      LOG.log(Level.FINE, "No saved theme or could not read store: " + e.getMessage());
    }
  }

  private void persistThemePreferenceSilently() {
    try {
      if (SceneTheme.defaultThemeId().equals(themeId)) {
        sessionStore.saveThemeId(null);
      } else {
        sessionStore.saveThemeId(themeId);
      }
    } catch (IOException e) {
      LOG.log(Level.FINE, "Could not persist theme preference: " + e.getMessage());
    }
  }
}
