package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/**
 * @author Michael Lei
 */
class LLMOptionsTest {

  @Test
  void defaults_allFieldsNull() {
    LLMOptions opts = LLMOptions.defaults();
    assertNull(opts.maxTokens());
    assertNull(opts.temperature());
    assertNull(opts.timeoutSeconds());
    assertNull(opts.stream());
  }

  @Test
  void withMaxTokens_setsOnlyThatField() {
    LLMOptions opts = LLMOptions.defaults().withMaxTokens(20000);
    assertEquals(20000, opts.maxTokens());
    assertNull(opts.temperature());
    assertNull(opts.timeoutSeconds());
    assertNull(opts.stream());
  }

  @Test
  void withTemperature_setsOnlyThatField() {
    LLMOptions opts = LLMOptions.defaults().withTemperature(0.9);
    assertEquals(0.9, opts.temperature());
    assertNull(opts.maxTokens());
    assertNull(opts.timeoutSeconds());
    assertNull(opts.stream());
  }

  @Test
  void withTimeoutSeconds_setsOnlyThatField() {
    LLMOptions opts = LLMOptions.defaults().withTimeoutSeconds(300);
    assertEquals(300, opts.timeoutSeconds());
    assertNull(opts.maxTokens());
    assertNull(opts.temperature());
    assertNull(opts.stream());
  }

  @Test
  void withStream_setsOnlyThatField() {
    LLMOptions opts = LLMOptions.defaults().withStream(true);
    assertEquals(true, opts.stream());
    assertNull(opts.maxTokens());
    assertNull(opts.temperature());
    assertNull(opts.timeoutSeconds());
  }

  @Test
  void chained_retainsAllFields() {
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
