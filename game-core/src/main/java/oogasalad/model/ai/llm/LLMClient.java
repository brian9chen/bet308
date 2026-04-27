package oogasalad.model.ai.llm;

import java.util.function.Consumer;

/**
 * Abstraction over an LLM API. Implementations handle HTTP transport, auth, and response
 * extraction. The contract is simple: send a prompt string, get a completion string back.
 *
 * @author Brian Chen
 */
public interface LLMClient {

  /**
   * Sends a prompt to the language model and returns its text response.
   *
   * @param prompt the full prompt to send
   * @return the model's response text
   * @throws LLMException if the API call fails for any reason
   */
  String complete(String prompt) throws LLMException;

  /**
   * Sends a system message and user message as separate roles.
   * Defaults to concatenating them into a single prompt.
   *
   * @param systemMessage instructions/persona for the model
   * @param userMessage   the game-state / query content
   * @return the model's response text
   * @throws LLMException if the API call fails for any reason
   */
  default String complete(String systemMessage, String userMessage) throws LLMException {
    return complete(systemMessage + "\n\n" + userMessage);
  }

  /**
   * Sends a system/user message pair with per-call sampling overrides. Implementations that
   * don't honor options should fall back to the two-arg form; the default here does exactly
   * that for back-compat with alternate {@link LLMClient}s.
   *
   * @param systemMessage instructions/persona for the model
   * @param userMessage   the game-state / query content
   * @param options       per-call overrides; null fields mean "use client default"
   * @return the model's response text
   * @throws LLMException if the API call fails for any reason
   */
  default String complete(String systemMessage, String userMessage, LLMOptions options)
      throws LLMException {
    return complete(systemMessage, userMessage);
  }

  /**
   * Streams assistant text as it arrives (OpenAI-compatible {@code stream: true} SSE). Invokes
   * {@code onDelta} with each decoded content fragment; implementations that do not support
   * streaming may fall back to {@link #complete(String, String, LLMOptions)} and pass the full
   * string once.
   *
   * @param onDelta invoked for each non-empty text delta; may be {@code null} to discard deltas
   *                while still consuming the stream
   */
  default void completeStreaming(
      String systemMessage, String userMessage, LLMOptions options, Consumer<String> onDelta)
      throws LLMException {
    String full = complete(systemMessage, userMessage, options);
    if (onDelta != null && full != null && !full.isEmpty()) {
      onDelta.accept(full);
    }
  }

  /**
   * Wraps any LLM API failure (network, auth, rate limit, malformed response, etc.).
   */
  class LLMException extends Exception {
    public LLMException(String message) {
      super(message);
    }

    public LLMException(String message, Throwable cause) {
      super(message, cause);
    }
  }
}
