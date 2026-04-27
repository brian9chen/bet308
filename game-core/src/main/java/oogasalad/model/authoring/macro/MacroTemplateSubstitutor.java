package oogasalad.model.authoring.macro;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Replaces {@code ${key}} placeholders in macro JSON text before parsing. Keys must match {@link
 * MacroParameterSpec#key()} values.
 *
 * @author Andrew Li
 */
public final class MacroTemplateSubstitutor {

  private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([a-zA-Z0-9_]+)}");

  private MacroTemplateSubstitutor() {}

  /**
   * Substitutes all {@code ${key}} occurrences using the given map. Missing keys leave the
   * placeholder unchanged.
   */
  public static String substitute(String template, Map<String, String> values) {
    if (template == null || template.isEmpty() || values == null || values.isEmpty()) {
      return template;
    }
    Matcher m = PLACEHOLDER.matcher(template);
    StringBuilder sb = new StringBuilder();
    while (m.find()) {
      String key = m.group(1);
      String replacement = values.getOrDefault(key, m.group(0));
      m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
    }
    m.appendTail(sb);
    return sb.toString();
  }
}
