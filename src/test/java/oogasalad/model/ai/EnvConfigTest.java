package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * {@link EnvConfig} loads {@code .env} at class initialization; tests only assert safe keys.
 *
 * @author Brian Chen
 */
class EnvConfigTest {

  @Test
  void get_unknownKey_returnsNullUnlessSetInEnvironment() {
    String key = "OOGASALAD_TEST_NO_SUCH_KEY_" + UUID.randomUUID();
    assertNull(System.getenv(key));
    assertNull(EnvConfig.get(key));
    assertFalse(EnvConfig.isPresent(key));
  }

  @Test
  void pathKey_normallyExistsOnUnix() {
    String path = EnvConfig.get("PATH");
    if (path != null) {
      assertFalse(path.isBlank());
      assertNotNull(EnvConfig.get("PATH"));
    }
  }
}
