package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import oogasalad.model.ai.llm.LLMClient.LLMException;
import org.junit.jupiter.api.Test;

class LLMExceptionTest {

  @Test
  void messageOnlyConstructor_preservesMessage() {
    LLMException ex = new LLMException("rate limited");
    assertEquals("rate limited", ex.getMessage());
  }

  @Test
  void messageAndCauseConstructor_chainsCause() {
    Throwable cause = new IllegalStateException("root");
    LLMException ex = new LLMException("wrapped", cause);
    assertEquals("wrapped", ex.getMessage());
    assertSame(cause, ex.getCause());
  }
}
