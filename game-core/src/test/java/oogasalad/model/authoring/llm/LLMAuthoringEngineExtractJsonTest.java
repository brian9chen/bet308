package oogasalad.model.authoring.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * @author Michael Lei
 */
class LLMAuthoringEngineExtractJsonTest {

  @Test
  void extractJsonObject_OnlyJsonObject_ReturnsUnchanged() throws LLMAuthoringException {
    assertEquals("{\"a\":1}", LLMAuthoringEngine.extractJsonObject("{\"a\":1}"));
  }

  @Test
  void extractJsonObject_MarkdownFencedObject_StripsCodeFence() throws LLMAuthoringException {
    String fenced = "```json\n{\"a\":1}\n```";
    assertEquals("{\"a\":1}", LLMAuthoringEngine.extractJsonObject(fenced));
  }

  @Test
  void extractJsonObject_ProseBeforeAndAfter_ExtractsInnerObject() throws LLMAuthoringException {
    String prefaced = "Sure, here is your game:\n{\"a\":1}\nHope this helps!";
    assertEquals("{\"a\":1}", LLMAuthoringEngine.extractJsonObject(prefaced));
  }

  @Test
  void extractJsonObject_ThinkAndFinalJsonStream_ReturnsObjectAfterMarker() throws LLMAuthoringException {
    String streamed =
        "THINK: plan zones\nFINAL_JSON:\n{\"meta\":{\"name\":\"G\"},\"a\":1}";
    assertEquals("{\"meta\":{\"name\":\"G\"},\"a\":1}",
        LLMAuthoringEngine.extractJsonObject(streamed));
  }

  @Test
  void extractJsonObject_TopLevelNesting_PreservesEntireObject() throws LLMAuthoringException {
    String nested = "{\"meta\":{\"name\":\"x\"},\"zones\":{\"hand\":{\"id\":\"hand\"}}}";
    assertEquals(nested, LLMAuthoringEngine.extractJsonObject(nested));
  }

  @Test
  void extractJsonObject_BracesInStringValue_DoesNotEndObjectEarly() throws LLMAuthoringException {
    String tricky = "{\"filter\":\"suit == '}'\",\"n\":1}";
    assertEquals(tricky, LLMAuthoringEngine.extractJsonObject(tricky));
  }

  @Test
  void extractJsonObject_EscapedQuoteInString_ParsesFullValue() throws LLMAuthoringException {
    String tricky = "{\"label\":\"He said \\\"}\\\" loudly\",\"n\":1}";
    assertEquals(tricky, LLMAuthoringEngine.extractJsonObject(tricky));
  }

  @Test
  void extractJsonObject_NoObjectBrace_ThrowsException() {
    assertThrows(LLMAuthoringException.class,
        () -> LLMAuthoringEngine.extractJsonObject("no json here"));
  }

  @Test
  void extractJsonObject_UnclosedObject_ThrowsException() {
    assertThrows(LLMAuthoringException.class,
        () -> LLMAuthoringEngine.extractJsonObject("{\"a\": 1"));
  }

  @Test
  void extractJsonObject_NullString_ThrowsException() {
    assertThrows(LLMAuthoringException.class,
        () -> LLMAuthoringEngine.extractJsonObject(null));
  }
}
