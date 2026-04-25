package oogasalad.net;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ClientSettingsTest {

  private static final String PROP = "oogasalad.server.url";

  @AfterEach
  void clearServerUrlProperty() {
    System.clearProperty(PROP);
  }

  @Test
  void serverBaseUrl_usesPropertyWhenSet_trimsAndStripsSlash() {
    System.setProperty(PROP, "  http://auth.example/  ");
    assertEquals("http://auth.example", ClientSettings.serverBaseUrl());
  }

  @Test
  void serverWebSocketBaseUrl_httpBecomesWs() {
    System.setProperty(PROP, "http://127.0.0.1:7070");
    assertEquals("ws://127.0.0.1:7070", ClientSettings.serverWebSocketBaseUrl());
  }

  @Test
  void serverWebSocketBaseUrl_httpsBecomesWss() {
    System.setProperty(PROP, "https://api.example:9443");
    assertEquals("wss://api.example:9443", ClientSettings.serverWebSocketBaseUrl());
  }

  @Test
  void serverWebSocketBaseUrl_otherSchemeIsPrefixedWithWs() {
    System.setProperty(PROP, "ftp://files.example");
    assertEquals("ws://ftp://files.example", ClientSettings.serverWebSocketBaseUrl());
  }
}
