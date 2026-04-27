package oogasalad.model.ai.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import oogasalad.model.ai.llm.LLMClient.LLMException;
import org.junit.jupiter.api.Test;

/**
 * Network-free checks for {@link OpenAIClient}.
 *
 * @author Brian Chen
 */
class OpenAIClientTest {

  @Test
  void OpenAIClient_NullApiKey_ThrowsNullPointer() {
    assertThrows(NullPointerException.class, () -> new OpenAIClient(null));
  }

  @Test
  void OpenAIClient_NullModelOrBaseUrl_ThrowsNullPointer() {
    assertThrows(NullPointerException.class, () -> new OpenAIClient("k", null, "http://x"));
    assertThrows(NullPointerException.class, () -> new OpenAIClient("k", "m", null));
  }

  @Test
  void complete_NullOrMissingMessageFragment_ThrowsNullPointer() {
    OpenAIClient client = new OpenAIClient("dummy-key", "m", "http://127.0.0.1:9/nope");
    assertThrows(NullPointerException.class, () -> client.complete((String) null));
    assertThrows(NullPointerException.class, () -> client.complete("sys", null));
  }

  @Test
  void LLMException_ChainedConstructor_PreservesMessageAndCause() {
    Exception cause = new IllegalStateException("x");
    LLMException ex = new LLMException("m", cause);
    assertEquals("m", ex.getMessage());
    assertEquals(cause, ex.getCause());
  }

  @Test
  void parseSseStream_StreamingDeltas_CollectsToConcatenatedText() throws Exception {
    String sse =
        "data: {\"choices\":[{\"delta\":{\"content\":\"He\"}}]}\n"
            + "\n"
            + "data: {\"choices\":[{\"delta\":{\"content\":\"llo\"}}]}\n"
            + "data: [DONE]\n";
    List<String> parts = new ArrayList<>();
    OpenAIClient.parseSseStream(
        new ByteArrayInputStream(sse.getBytes(StandardCharsets.UTF_8)), parts::add);
    assertEquals("Hello", String.join("", parts));
  }
}
