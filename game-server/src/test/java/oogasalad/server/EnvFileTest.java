package oogasalad.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EnvFileTest {

  @Test
  void parsesKeyValuePairsAndIgnoresCommentsAndQuotes(@TempDir Path dir) throws Exception {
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
