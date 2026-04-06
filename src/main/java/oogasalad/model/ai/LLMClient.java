package oogasalad.model.ai;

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
