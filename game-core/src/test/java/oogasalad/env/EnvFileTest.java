package oogasalad.env;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EnvFileTest {

  @Test
  void get_MadeUpKey_AbsentInEnvFileAndGetReturnsNull() {
    String key = "OOGASALAD_TEST_NO_SUCH_KEY_" + UUID.randomUUID();
    assertNull(System.getenv(key));
    assertNull(EnvFile.get(key));
    assertFalse(EnvFile.isPresent(key));
  }

  @Test
  void get_PathKeyWhenSet_NonBlankProcessEnv() {
    String path = EnvFile.get("PATH");
    if (path != null) {
      assertFalse(path.isBlank());
      assertNotNull(EnvFile.get("PATH"));
    }
  }

  @Test
  void loadFromPath_SampleFile_StripsCommentQuotesAndBlanks(@TempDir Path dir) throws Exception {
    Path env = dir.resolve(".env");
    Files.writeString(env, """
        # a comment
        PORT=7070
        DB_URL="jdbc:postgresql://localhost:5432/oogasalad"
        DB_USER='oogasalad'
        BLANK=

        """);
    Map<String, String> parsed = EnvFile.loadFromPath(env);
    assertEquals("7070", parsed.get("PORT"));
    assertEquals("jdbc:postgresql://localhost:5432/oogasalad", parsed.get("DB_URL"));
    assertEquals("oogasalad", parsed.get("DB_USER"));
    assertEquals("", parsed.get("BLANK"));
    assertNull(parsed.get("MISSING"));
  }
}
