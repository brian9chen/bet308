package oogasalad.i18n;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class SpanishBundleSanitizationTest {

  private static final Pattern NON_ASCII = Pattern.compile("[^\\x00-\\x7F]");
  private static final Pattern QUESTION_MARK_PLACEHOLDER =
      Pattern.compile("[\\p{Alnum}]\\?[\\p{Alnum}]");
  private static final Pattern ESCAPED_SPANISH_ACCENT_OR_PUNCTUATION =
      Pattern.compile(
          "\\\\u00(?:a1|bf|c1|c9|cd|d1|d3|da|e1|e9|ed|f1|f3|fa)",
          Pattern.CASE_INSENSITIVE);

  @Test
  void spanishBundle_keepsUiTextAsciiOnly() throws Exception {
    List<String> offenders = matchingLines(line -> NON_ASCII.matcher(line).find());
    assertTrue(
        offenders.isEmpty(),
        () -> "Spanish bundle should stay ASCII-only to avoid unsupported accented glyphs: "
            + offenders);
  }

  @Test
  void spanishBundle_doesNotContainQuestionMarkPlaceholdersInsideWords() throws Exception {
    List<String> offenders = matchingLines(line -> QUESTION_MARK_PLACEHOLDER.matcher(line).find());
    assertTrue(
        offenders.isEmpty(),
        () -> "Spanish bundle still contains corrupted in-word '?' placeholders: " + offenders);
  }

  @Test
  void spanishBundle_doesNotContainEscapedSpanishAccentsOrInvertedPunctuation() throws Exception {
    List<String> offenders = matchingLines(
        line -> ESCAPED_SPANISH_ACCENT_OR_PUNCTUATION.matcher(line).find());
    assertTrue(
        offenders.isEmpty(),
        () -> "Spanish bundle still contains escaped accented Spanish characters: " + offenders);
  }

  private static List<String> matchingLines(Predicate<String> predicate)
      throws URISyntaxException, java.io.IOException {
    List<String> lines = Files.readAllLines(spanishBundlePath(), StandardCharsets.UTF_8);
    List<String> offenders = new ArrayList<>();
    for (int i = 0; i < lines.size(); i++) {
      String line = lines.get(i);
      if (line.isBlank() || line.startsWith("#")) {
        continue;
      }
      if (predicate.test(line)) {
        offenders.add((i + 1) + ":" + line);
      }
    }
    return offenders;
  }

  private static Path spanishBundlePath() throws URISyntaxException {
    return Path.of(
        Objects.requireNonNull(
            SpanishBundleSanitizationTest.class.getClassLoader()
                .getResource("i18n/Spanish.properties"),
            "Missing Spanish bundle resource")
            .toURI());
  }
}
