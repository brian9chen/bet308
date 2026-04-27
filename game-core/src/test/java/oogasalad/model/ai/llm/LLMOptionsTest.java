package oogasalad.model.ai.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/**
 * @author Michael Lei
 */
class LLMOptionsTest {

  @Test
  void defaults_FreshInstance_AllOptionalFieldsNull() {
    LLMOptions opts = LLMOptions.defaults();
    assertNull(opts.maxTokens());
    assertNull(opts.temperature());
    assertNull(opts.timeoutSeconds());
    assertNull(opts.stream());
  }

  @Test
  void withMaxTokens_Only_UpdatesMaxTokens() {
    LLMOptions opts = LLMOptions.defaults().withMaxTokens(20000);
    assertEquals(20000, opts.maxTokens());
    assertNull(opts.temperature());
    assertNull(opts.timeoutSeconds());
    assertNull(opts.stream());
  }

  @Test
  void withTemperature_Only_UpdatesTemperature() {
    LLMOptions opts = LLMOptions.defaults().withTemperature(0.9);
    assertEquals(0.9, opts.temperature());
    assertNull(opts.maxTokens());
    assertNull(opts.timeoutSeconds());
    assertNull(opts.stream());
  }

  @Test
  void withTimeoutSeconds_Only_UpdatesTimeoutSeconds() {
    LLMOptions opts = LLMOptions.defaults().withTimeoutSeconds(300);
    assertEquals(300, opts.timeoutSeconds());
    assertNull(opts.maxTokens());
    assertNull(opts.temperature());
    assertNull(opts.stream());
  }

  @Test
  void withStream_Only_UpdatesStream() {
    LLMOptions opts = LLMOptions.defaults().withStream(true);
    assertEquals(true, opts.stream());
    assertNull(opts.maxTokens());
    assertNull(opts.temperature());
    assertNull(opts.timeoutSeconds());
  }

  @Test
  void withMethodsChained_ProducesOptionsWithAllFields() {
    LLMOptions opts = LLMOptions.defaults()
        .withMaxTokens(8000)
        .withTemperature(0.2)
        .withTimeoutSeconds(300)
        .withStream(false);
    assertEquals(8000, opts.maxTokens());
    assertEquals(0.2, opts.temperature());
    assertEquals(300, opts.timeoutSeconds());
    assertEquals(false, opts.stream());
  }
}
