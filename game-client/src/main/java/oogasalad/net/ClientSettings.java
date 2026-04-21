package oogasalad.net;

/**
 * Resolves the game server base URL. Override with {@code -Doogasalad.server.url=...}, the
 * {@code OOGASALAD_SERVER_URL} environment variable, or a matching entry in the repo's
 * {@code .env} file.
 */
public final class ClientSettings {

  private static final String PROP = "oogasalad.server.url";
  private static final String ENV = "OOGASALAD_SERVER_URL";
  private static final String DEFAULT = "http://localhost:7070";

  private ClientSettings() {
  }

  /**
   * WebSocket origin derived from {@link #serverBaseUrl()} ({@code http}→{@code ws}, {@code https}→{@code wss}).
   */
  public static String serverWebSocketBaseUrl() {
    String http = serverBaseUrl();
    if (http.startsWith("https://")) {
      return "wss://" + http.substring("https://".length());
    }
    if (http.startsWith("http://")) {
      return "ws://" + http.substring("http://".length());
    }
    return "ws://" + http;
  }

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

  private static String stripTrailingSlash(String u) {
    return u.endsWith("/") ? u.substring(0, u.length() - 1) : u;
  }
}
