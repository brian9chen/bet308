package oogasalad.model.authoring.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class LLMAuthoringExceptionTest {

  @Test
  void messageConstructor() {
    LLMAuthoringException ex = new LLMAuthoringException("bad json");
    assertEquals("bad json", ex.getMessage());
  }

  @Test
  void messageAndCauseConstructor() {
    Throwable cause = new RuntimeException("root");
    LLMAuthoringException ex = new LLMAuthoringException("outer", cause);
    assertEquals("outer", ex.getMessage());
    assertSame(cause, ex.getCause());
  }
}
