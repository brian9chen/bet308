package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;

import oogasalad.model.ai.LLMClient.LLMException;
import org.junit.jupiter.api.Test;

/**
 * @author Brian Chen
 */
class LLMClientDefaultMethodTest {

  @Test
  void defaultComplete_concatenatesSystemAndUser() throws LLMException {
    LLMClient client = prompt -> {
      assertEquals("sys\n\nuser", prompt);
      return "done";
    };
    assertEquals("done", client.complete("sys", "user"));
  }
}
