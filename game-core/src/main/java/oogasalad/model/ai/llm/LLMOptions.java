package oogasalad.model.ai.llm;

/**
 * Per-call overrides for {@link LLMClient} sampling parameters. Any field left {@code null}
 * means "use the client's built-in default" — existing callers that don't pass options get
 * today's behavior unchanged.
 *
 * <p>Kept as a record so adding new knobs (e.g. streaming) doesn't require another overload on
 * {@link LLMClient}.
 *
 * @author Michael Lei
 */
public record LLMOptions(
    Integer maxTokens, Double temperature, Integer timeoutSeconds, Boolean stream) {

  public static LLMOptions defaults() {
    return new LLMOptions(null, null, null, null);
  }

  public LLMOptions withMaxTokens(int n) {
    return new LLMOptions(n, temperature, timeoutSeconds, stream);
  }

  public LLMOptions withTemperature(double t) {
    return new LLMOptions(maxTokens, t, timeoutSeconds, stream);
  }

  public LLMOptions withTimeoutSeconds(int s) {
    return new LLMOptions(maxTokens, temperature, s, stream);
  }

  /**
   * When {@code true}, authoring callers may use a streaming prompt and SSE completion; when
   * {@code false} or {@code null}, non-streaming behavior is used.
   */
  public LLMOptions withStream(boolean enabled) {
    return new LLMOptions(maxTokens, temperature, timeoutSeconds, enabled);
  }
}
