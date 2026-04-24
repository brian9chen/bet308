package oogasalad.model.authoring;

/**
 * A typed game parameter accessible in expressions via {@code $params.<name>}. Parameters are
 * constant during a game session unless modified by a {@code setParam} action.
 *
 * @param type value type: {@code "number"}, {@code "string"}, or {@code "boolean"}
 * @param defaultValue initial value (boxed as {@link Number}, {@link String}, or {@link Boolean})
 * @author Michael Lei
 */
public record GameParameter(
    String type,
    Object defaultValue
) {

  /** Convenience alias used by Gson when the JSON key is {@code "default"}. */
  public Object getDefault() {
    return defaultValue;
  }
}
