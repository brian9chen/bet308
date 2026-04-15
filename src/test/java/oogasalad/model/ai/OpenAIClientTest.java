package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import oogasalad.model.ai.LLMClient.LLMException;
import org.junit.jupiter.api.Test;

/**
 * Network-free checks for {@link OpenAIClient}.
 *
 * @author Brian Chen
 */
class OpenAIClientTest {

  @Test
  void constructor_rejectsNullKey() {
    assertThrows(NullPointerException.class, () -> new OpenAIClient(null));
  }

  @Test
  void constructor_rejectsNullModelOrEndpoint() {
    assertThrows(NullPointerException.class, () -> new OpenAIClient("k", null, "http://x"));
    assertThrows(NullPointerException.class, () -> new OpenAIClient("k", "m", null));
  }

  @Test
  void complete_rejectsNullUserMessage() {
    OpenAIClient client = new OpenAIClient("dummy-key", "m", "http://127.0.0.1:9/nope");
    assertThrows(NullPointerException.class, () -> client.complete((String) null));
    assertThrows(NullPointerException.class, () -> client.complete("sys", null));
  }

  @Test
  void llmException_wrapsCause() {
    Exception cause = new IllegalStateException("x");
    LLMException ex = new LLMException("m", cause);
    assertEquals("m", ex.getMessage());
    assertEquals(cause, ex.getCause());
  }
}
