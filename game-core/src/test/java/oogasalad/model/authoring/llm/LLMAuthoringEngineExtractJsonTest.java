package oogasalad.model.authoring.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * @author Michael Lei
 */
class LLMAuthoringEngineExtractJsonTest {

  @Test
  void extractJsonObject_bareObject() throws LLMAuthoringException {
    assertEquals("{\"a\":1}", LLMAuthoringEngine.extractJsonObject("{\"a\":1}"));
  }

  @Test
  void extractJsonObject_stripsMarkdownFences() throws LLMAuthoringException {
    String fenced = "```json\n{\"a\":1}\n```";
    assertEquals("{\"a\":1}", LLMAuthoringEngine.extractJsonObject(fenced));
  }

  @Test
  void extractJsonObject_stripsPrefaceProse() throws LLMAuthoringException {
    String prefaced = "Sure, here is your game:\n{\"a\":1}\nHope this helps!";
    assertEquals("{\"a\":1}", LLMAuthoringEngine.extractJsonObject(prefaced));
  }

  @Test
  void extractJsonObject_stripsStreamingPrefix() throws LLMAuthoringException {
    String streamed =
        "THINK: plan zones\nFINAL_JSON:\n{\"meta\":{\"name\":\"G\"},\"a\":1}";
    assertEquals("{\"meta\":{\"name\":\"G\"},\"a\":1}",
        LLMAuthoringEngine.extractJsonObject(streamed));
  }

  @Test
  void extractJsonObject_handlesNestedBraces() throws LLMAuthoringException {
    String nested = "{\"meta\":{\"name\":\"x\"},\"zones\":{\"hand\":{\"id\":\"hand\"}}}";
    assertEquals(nested, LLMAuthoringEngine.extractJsonObject(nested));
  }

  @Test
  void extractJsonObject_ignoresBracesInsideStrings() throws LLMAuthoringException {
    String tricky = "{\"filter\":\"suit == '}'\",\"n\":1}";
    assertEquals(tricky, LLMAuthoringEngine.extractJsonObject(tricky));
  }

  @Test
  void extractJsonObject_ignoresEscapedQuotesInStrings() throws LLMAuthoringException {
    String tricky = "{\"label\":\"He said \\\"}\\\" loudly\",\"n\":1}";
    assertEquals(tricky, LLMAuthoringEngine.extractJsonObject(tricky));
  }

  @Test
  void extractJsonObject_throwsOnNoBrace() {
    assertThrows(LLMAuthoringException.class,
        () -> LLMAuthoringEngine.extractJsonObject("no json here"));
  }

  @Test
  void extractJsonObject_throwsOnUnclosed() {
    assertThrows(LLMAuthoringException.class,
        () -> LLMAuthoringEngine.extractJsonObject("{\"a\": 1"));
  }

  @Test
  void extractJsonObject_throwsOnNull() {
    assertThrows(LLMAuthoringException.class,
        () -> LLMAuthoringEngine.extractJsonObject(null));
  }
}
