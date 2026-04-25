package oogasalad.server.users;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ProfileCatalogTest {

  @Test
  void isLanguageSupported_acceptsBundledCodes() {
    assertTrue(ProfileCatalog.isLanguageSupported("en"));
    assertTrue(ProfileCatalog.isLanguageSupported("es"));
  }

  @Test
  void isLanguageSupported_rejectsUnknownAndNull() {
    assertFalse(ProfileCatalog.isLanguageSupported("fr"));
    assertFalse(ProfileCatalog.isLanguageSupported(null));
    assertFalse(ProfileCatalog.isLanguageSupported(""));
  }

  @Test
  void isAvatar_acceptsCatalogIds() {
    assertTrue(ProfileCatalog.isAvatar("default"));
    assertTrue(ProfileCatalog.isAvatar("robot"));
  }

  @Test
  void isAvatar_rejectsUnknownAndNull() {
    assertFalse(ProfileCatalog.isAvatar("nope"));
    assertFalse(ProfileCatalog.isAvatar(null));
  }
}
