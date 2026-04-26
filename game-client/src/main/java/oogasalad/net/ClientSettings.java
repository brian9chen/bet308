package oogasalad.net;

import oogasalad.env.EnvFile;

/**
 * Resolves game-server base URLs. Two separate origins are supported so the remote VM can handle
 * auth/profile/saves while a local (or different) server handles multiplayer rooms and WebSockets.
 *
 * <ul>
 *   <li>{@link #serverBaseUrl()} — auth, profile, cloud saves ({@code OOGASALAD_SERVER_URL})</li>
 *   <li>{@link #multiplayerBaseUrl()} — {@code POST /rooms} and WebSocket
 *       ({@code OOGASALAD_MULTIPLAYER_URL}, falls back to {@code OOGASALAD_SERVER_URL})</li>
 * </ul>
 *
 * @author Brian Chen
 * @author Andrew Li
 */
public final class ClientSettings {

  private static final String PROP = "oogasalad.server.url";
  /** When set, overrides .env and points multiplayer HTTP/WebSocket at this origin. Blank = use
   * {@link #serverBaseUrl()} (ignores {@code OOGASALAD_MULTIPLAYER_URL}) so unit tests and CI can
   * isolate from a developer {@code .env} file. */
  private static final String MP_PROP = "oogasalad.multiplayer.url";
  private static final String ENV = "OOGASALAD_SERVER_URL";
  private static final String MP_ENV = "OOGASALAD_MULTIPLAYER_URL";
  private static final String DEFAULT = "http://localhost:7070";

  private ClientSettings() {
  }

  /**
   * WebSocket origin for multiplayer ({@code http}→{@code ws}, {@code https}→{@code wss}),
   * derived from {@link #multiplayerBaseUrl()}.
   */
  public static String serverWebSocketBaseUrl() {
    return toWs(multiplayerBaseUrl());
  }

  /** Base URL for auth, profile, and cloud saves. */
  public static String serverBaseUrl() {
    String prop = System.getProperty(PROP);
    if (prop != null && !prop.isBlank()) {
      return stripTrailingSlash(prop.trim());
    }
    String env = EnvFile.get(ENV);
    if (env != null && !env.isBlank()) {
      return stripTrailingSlash(env.trim());
    }
    return DEFAULT;
  }

  /**
   * Base URL for multiplayer HTTP ({@code POST /rooms}) and WebSocket connections. Resolution
   * order: JVM {@code oogasalad.multiplayer.url} (if set; blank means {@link #serverBaseUrl()}),
   * then {@code OOGASALAD_MULTIPLAYER_URL}, then {@link #serverBaseUrl()}.
   */
  public static String multiplayerBaseUrl() {
    String mpOverride = System.getProperty(MP_PROP);
    if (mpOverride != null) {
      if (mpOverride.isBlank()) {
        return serverBaseUrl();
      }
      return stripTrailingSlash(mpOverride.trim());
    }
    String mp = EnvFile.get(MP_ENV);
    if (mp != null && !mp.isBlank()) {
      return stripTrailingSlash(mp.trim());
    }
    return serverBaseUrl();
  }

  private static String toWs(String http) {
    if (http.startsWith("https://")) {
      return "wss://" + http.substring("https://".length());
    }
    if (http.startsWith("http://")) {
      return "ws://" + http.substring("http://".length());
    }
    return "ws://" + http;
  }

  private static String stripTrailingSlash(String u) {
    return u.endsWith("/") ? u.substring(0, u.length() - 1) : u;
  }
}
