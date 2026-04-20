package oogasalad.model.authoring.llm;

/**
 * Thrown when the LLM authoring pipeline fails — e.g. LLM call errored out, response didn't
 * contain parseable JSON, loader rejected the JSON, or validation still failed after the
 * repair turn. The message should be user-displayable (surfaces in the authoring dialog).
 *
 * @author Michael Lei
 */
public class LLMAuthoringException extends Exception {

  public LLMAuthoringException(String message) {
    super(message);
  }

  public LLMAuthoringException(String message, Throwable cause) {
    super(message, cause);
  }
}
