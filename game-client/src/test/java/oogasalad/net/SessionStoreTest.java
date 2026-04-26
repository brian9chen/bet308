package oogasalad.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionStoreTest {

  @Test
  void saveToken_HappyPath_LoadReturnsSameTokenAndBaseUrl(@TempDir Path dir) throws IOException {
    Path f = dir.resolve("session.properties");
    SessionStore store = new SessionStore(f);
    store.saveToken("abc-token", "http://localhost:9999");
    assertEquals("abc-token", store.loadToken());
    assertEquals("http://localhost:9999", store.loadSavedBaseUrlOrNull());
  }

  @Test
  void loadToken_MissingSessionFile_ReturnsNull(@TempDir Path dir) throws IOException {
    SessionStore store = new SessionStore(dir.resolve("nope.properties"));
    assertNull(store.loadToken());
  }

  @Test
  void saveToken_BlankBaseUrl_OmitsBaseFromProperties(@TempDir Path dir) throws IOException {
    Path f = dir.resolve("session.properties");
    SessionStore store = new SessionStore(f);
    store.saveToken("tok-only", "   ");
    assertNull(store.loadSavedBaseUrlOrNull());
    assertEquals("tok-only", store.loadToken());
  }

  @Test
  void clear_AfterSave_RemovesFileAndNullsToken(@TempDir Path dir) throws IOException {
    Path f = dir.resolve("session.properties");
    SessionStore store = new SessionStore(f);
    store.saveToken("x", "http://h");
    store.clear();
    assertNull(store.loadToken());
    assertFalse(Files.exists(f));
  }
}
