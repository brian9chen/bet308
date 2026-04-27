package oogasalad.model.ai.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import oogasalad.model.ai.llm.LLMClient.LLMException;
import org.junit.jupiter.api.Test;

/**
 * @author Brian Chen
 */
class LLMClientDefaultMethodTest {

  @Test
  void defaultComplete_TwoStringArguments_ConcatenatesToSinglePrompt() throws LLMException {
    LLMClient client = prompt -> {
      assertEquals("sys\n\nuser", prompt);
      return "done";
    };
    assertEquals("done", client.complete("sys", "user"));
  }

  @Test
  void defaultCompleteStreaming_Collector_ReceivesFullCompletionFromDefaultComplete() throws LLMException {
    LLMClient client = prompt -> "abc";
    List<String> deltas = new ArrayList<>();
    client.completeStreaming("s", "u", LLMOptions.defaults(), deltas::add);
    assertEquals(List.of("abc"), deltas);
  }

  @Test
  void defaultComplete_threeArgDelegatesToSinglePrompt() throws LLMException {
    LLMClient client = prompt -> prompt;
    String out = client.complete("a", "b", LLMOptions.defaults());
    assertEquals("a\n\nb", out);
  }

  @Test
  void defaultCompleteStreaming_nullOnDelta_doesNotThrow() throws LLMException {
    LLMClient client = prompt -> "ok";
    client.completeStreaming("s", "u", LLMOptions.defaults(), null);
  }

  @Test
  void defaultCompleteStreaming_emptyCompletion_skipsDelta() throws LLMException {
    LLMClient client = prompt -> "";
    List<String> deltas = new ArrayList<>();
    client.completeStreaming("s", "u", LLMOptions.defaults(), deltas::add);
    assertTrue(deltas.isEmpty());
  }
}
