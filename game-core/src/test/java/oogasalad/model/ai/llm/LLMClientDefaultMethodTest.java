package oogasalad.model.ai.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
