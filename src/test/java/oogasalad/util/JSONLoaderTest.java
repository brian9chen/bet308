package oogasalad.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonSyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * JSON loading behavior (ZOMBIES-aligned: happy, sad, boundary).
 *
 * <p>Uses temp files so tests do not depend on {@code user.dir} or bundled {@code data/}.
 *
 * @author Ashley Ruan
 */
class JSONLoaderTest {

  private final JSONLoader loader = new JSONLoader();

  record SampleDto(String name, int count) {}

  @Test
  void happy_loadParsesRecordFromFilesystem(@TempDir Path dir) throws Exception {
    Path json = dir.resolve("sample.json");
    Files.writeString(
        json,
        """
        { "name": "hello", "count": 42 }
        """,
        StandardCharsets.UTF_8);

    SampleDto dto = loader.load(json.toString(), SampleDto.class);

    assertNotNull(dto);
    assertEquals("hello", dto.name());
    assertEquals(42, dto.count());
  }

  @Test
  void sad_missingFile_throwsIllegalArgumentException() {
    IllegalArgumentException ex =
        assertThrows(
            IllegalArgumentException.class,
            () -> loader.load("/nonexistent/path/that/does/not/exist/game.json", SampleDto.class));

    assertTrue(ex.getMessage().contains("not found") || ex.getMessage().contains("JSON"));
  }

  @Test
  void sad_malformedJson_throwsJsonSyntaxException(@TempDir Path dir) throws Exception {
    Path json = dir.resolve("bad.json");
    Files.writeString(json, "{ not json", StandardCharsets.UTF_8);

    assertThrows(JsonSyntaxException.class, () -> loader.load(json.toString(), SampleDto.class));
  }

  @Test
  void boundary_emptyObject_loadsWithoutThrowing(@TempDir Path dir) throws Exception {
    Path json = dir.resolve("empty.json");
    Files.writeString(json, "{}", StandardCharsets.UTF_8);

    SampleDto dto = loader.load(json.toString(), SampleDto.class);

    assertNotNull(dto);
    assertEquals(null, dto.name());
    assertEquals(0, dto.count());
  }

  @Test
  void exceptions_nullPath_throwsNullPointerException() {
    assertThrows(NullPointerException.class, () -> loader.load(null, SampleDto.class));
  }

  @Test
  void exceptions_nullClass_throwsNullPointerException(@TempDir Path dir) throws Exception {
    Path json = dir.resolve("x.json");
    Files.writeString(json, "{}", StandardCharsets.UTF_8);

    assertThrows(NullPointerException.class, () -> loader.load(json.toString(), null));
  }
}
