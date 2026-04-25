package oogasalad.net;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LanguageCodesTest {

  @Test
  void fromBundleName_handlesNullAndSpanishAndDefault() {
    assertEquals("en", LanguageCodes.fromBundleName(null));
    assertEquals("es", LanguageCodes.fromBundleName("i18n.Spanish"));
    assertEquals("en", LanguageCodes.fromBundleName("i18n.English"));
    assertEquals("en", LanguageCodes.fromBundleName("i18n.Unknown"));
  }

  @Test
  void bundleNameForCode_handlesSpanishAndDefault() {
    assertEquals("i18n.Spanish", LanguageCodes.bundleNameForCode("es"));
    assertEquals("i18n.Spanish", LanguageCodes.bundleNameForCode("ES"));
    assertEquals("i18n.English", LanguageCodes.bundleNameForCode("en"));
    assertEquals("i18n.English", LanguageCodes.bundleNameForCode("fr"));
  }
}

