package oogasalad.model.sentence;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SequencedMap;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.Phase;
import oogasalad.model.authoring.Procedure;
import oogasalad.model.authoring.Step;

/**
 * Projects {@link Step} trees into plain-English lines for authoring and tooling. Action wording is
 * driven primarily by {@code /schemas/action_schema.json} descriptions and parameter metadata.
 *
 * @author Andrew Li
 */
public final class StepSentenceFormatter {

  private static final int SHORT_LABEL_HEAD_MAX_CHARS = 48;
  private static final int SHORT_LABEL_TRUNCATE_CHARS = 45;

  private static final String DEFAULT_SCHEMA = "/schemas/action_schema.json";

  private final Map<String, ActionSchemaEntry> actionsByName;

  public StepSentenceFormatter() {
    this(loadSchema(DEFAULT_SCHEMA));
  }

  /**
   * For tests or custom schema paths.
   *
   * @param actionsByName map of action name → schema entry (description + ordered param names)
   */
  public StepSentenceFormatter(Map<String, ActionSchemaEntry> actionsByName) {
    this.actionsByName = Map.copyOf(actionsByName);
  }

  /** Phases and procedures in one bundle (same content as {@link #formatPhases} / {@link #formatProcedures}). */
  public FormattedGame formatGame(GameDefinition definition) {
    return new FormattedGame(formatPhases(definition), formatProcedures(definition));
  }

  /**
   * All phases in {@link GameDefinition#phaseOrder()}, each mapped to indented lines for every
   * step (including nested steps).
   */
  public SequencedMap<String, List<String>> formatPhases(GameDefinition definition) {
    SequencedMap<String, List<String>> out = new LinkedHashMap<>();
    for (String phaseName : definition.phaseOrder()) {
      Phase phase = definition.phases().get(phaseName);
      List<Step> steps = phase != null ? phase.steps() : List.of();
      out.put(phaseName, formatStepList(steps));
    }
    return out;
  }

  /**
   * Named procedures (including built-ins merged into the definition), each mapped to lines for
   * their step lists.
   */
  public Map<String, List<String>> formatProcedures(GameDefinition definition) {
    Map<String, List<String>> out = new LinkedHashMap<>();
    if (definition.procedures() == null) {
      return out;
    }
    for (Map.Entry<String, Procedure> e : definition.procedures().entrySet()) {
      out.put(e.getKey(), formatStepList(e.getValue().steps()));
    }
    return out;
  }

  /**
   * One readable line per step in execution order, with indentation for nesting depth.
   */
  public List<String> formatStepList(List<Step> steps) {
    if (steps == null) {
      return List.of();
    }
    List<String> lines = new ArrayList<>();
    appendSteps(steps, lines, 0);
    return lines;
  }

  /**
   * Short header line for control-flow steps, or the same full sentence as formatStepSummary for
   * actions and calls. Does not recurse into nested steps.
   *
   * @param step any step type
   * @return header text suitable for a sentence card title
   */
  public String formatHeader(Step step) {
    return switch (step) {
      case Step.If i -> "If " + i.condition();
      case Step.While w -> "While " + w.condition();
      case Step.ForEach f -> formatForEachHeader(f);
      case Step.Action a -> formatStepSummary(a);
      case Step.Call c -> formatStepSummary(c);
    };
  }

  /**
   * A single primary sentence for a step <em>without</em> expanding nested steps (control-flow steps
   * still describe their branch structure in one line where possible).
   */
  public String formatStepSummary(Step step) {
    return switch (step) {
      case Step.Action a -> formatActionSentence(a);
      case Step.Call c -> formatCallSentence(c);
      case Step.If i ->
          "If ("
              + i.condition()
              + "), then "
              + countSteps(i.thenSteps())
              + " step(s)"
              + (i.elseSteps() == null || i.elseSteps().isEmpty()
                  ? "."
                  : ", else " + countSteps(i.elseSteps()) + " step(s).");
      case Step.ForEach f -> formatForEachHeader(f) + ".";
      case Step.While w ->
          "While (" + w.condition() + "), repeat " + countSteps(w.steps()) + " step(s).";
    };
  }

  private static int countSteps(List<Step> steps) {
    if (steps == null) {
      return 0;
    }
    int n = 0;
    for (Step s : steps) {
      int nested = switch (s) {
        case Step.ForEach f -> countSteps(f.steps());
        case Step.If i -> countSteps(i.thenSteps()) + countSteps(i.elseSteps());
        case Step.While w -> countSteps(w.steps());
        case Step.Action _, Step.Call _ -> 0;
      };
      n += 1 + nested;
    }
    return n;
  }

  private void appendSteps(List<Step> steps, List<String> lines, int depth) {
    if (steps == null) {
      return;
    }
    String ind = "  ".repeat(depth);
    for (Step step : steps) {
      switch (step) {
        case Step.Action a -> lines.add(ind + formatActionSentence(a));
        case Step.Call c -> lines.add(ind + formatCallSentence(c));
        case Step.While w -> {
          lines.add(ind + "While (" + w.condition() + "):");
          appendSteps(w.steps(), lines, depth + 1);
        }
        case Step.ForEach f -> {
          lines.add(ind + formatForEachHeader(f) + ":");
          appendSteps(f.steps(), lines, depth + 1);
        }
        case Step.If i -> {
          lines.add(ind + "If (" + i.condition() + "):");
          lines.add(ind + "  Then:");
          appendSteps(i.thenSteps(), lines, depth + 2);
          if (i.elseSteps() != null && !i.elseSteps().isEmpty()) {
            lines.add(ind + "  Else:");
            appendSteps(i.elseSteps(), lines, depth + 2);
          }
        }
      }
    }
  }

  private String formatForEachHeader(Step.ForEach f) {
    StringBuilder sb = new StringBuilder();
    sb.append("For each ").append(f.variable()).append(" in ").append(f.target());
    if (f.where() != null && !f.where().isBlank()) {
      sb.append(" where ").append(f.where());
    }
    return sb.toString();
  }

  private String formatCallSentence(Step.Call c) {
    String name = c.procedure();
    if (c.args() == null || c.args().isEmpty()) {
      return "Run procedure \"" + name + "\".";
    }
    return "Run procedure \"" + name + "\" with " + formatArgMap(c.args()) + ".";
  }

  private String formatArgMap(Map<String, Object> args) {
    List<String> parts = new ArrayList<>();
    for (Map.Entry<String, Object> e : args.entrySet()) {
      parts.add(e.getKey() + " = " + valueToEnglish(e.getValue()));
    }
    return String.join(", ", parts);
  }

  private String formatActionSentence(Step.Action action) {
    String name = action.action();
    Map<String, Object> params = action.params() != null ? action.params() : Map.of();
    ActionSchemaEntry entry = actionsByName.get(name);
    if (entry == null) {
      return "Perform action \""
          + name
          + "\""
          + (params.isEmpty() ? "." : " with " + formatGenericParams(params) + ".");
    }
    StringBuilder sb = new StringBuilder();
    sb.append(sentenceCase(entry.description()));
    List<String> detailParts = new ArrayList<>();
    for (String paramName : entry.paramNamesInOrder()) {
      if (!params.containsKey(paramName)) {
        continue;
      }
      String label = entry.paramLabel(paramName);
      detailParts.add(label + " " + valueToEnglish(params.get(paramName)));
    }
    if (!detailParts.isEmpty()) {
      if (sb.charAt(sb.length() - 1) != '.') {
        sb.append('.');
      }
      sb.append(" ").append(String.join("; ", detailParts)).append(".");
    } else if (sb.charAt(sb.length() - 1) != '.') {
      sb.append('.');
    }
    return sb.toString();
  }

  private static String formatGenericParams(Map<String, Object> params) {
    List<String> parts = new ArrayList<>();
    for (Map.Entry<String, Object> e : params.entrySet()) {
      parts.add(e.getKey() + " = " + valueToEnglish(e.getValue()));
    }
    return String.join(", ", parts);
  }

  private static String sentenceCase(String description) {
    if (description == null || description.isEmpty()) {
      return "";
    }
    char c0 = description.charAt(0);
    if (Character.isLetter(c0) && Character.isLowerCase(c0)) {
      return Character.toUpperCase(c0) + description.substring(1);
    }
    return description;
  }

  private static String valueToEnglish(Object value) {
    if (value == null) {
      return "null";
    }
    if (value instanceof List<?> list) {
      List<String> bits = new ArrayList<>();
      for (Object o : list) {
        bits.add(String.valueOf(o));
      }
      return String.join(", ", bits);
    }
    if (value instanceof Map<?, ?> map) {
      if (map.isEmpty()) {
        return "{}";
      }
      return "(see nested parameters)";
    }
    return String.valueOf(value);
  }

  private static Map<String, ActionSchemaEntry> loadSchema(String resourcePath) {
    InputStream is = StepSentenceFormatter.class.getResourceAsStream(resourcePath);
    if (is == null) {
      return Map.of();
    }
    try (var reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
      JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
      Map<String, ActionSchemaEntry> map = new LinkedHashMap<>();
      for (Map.Entry<String, JsonElement> e : root.entrySet()) {
        String actionName = e.getKey();
        JsonObject ao = e.getValue().getAsJsonObject();
        String description =
            ao.has("description") ? ao.get("description").getAsString() : actionName;
        List<String> paramOrder = new ArrayList<>();
        Map<String, String> paramLabels = new LinkedHashMap<>();
        if (ao.has("params") && ao.get("params").isJsonArray()) {
          JsonArray pa = ao.getAsJsonArray("params");
          for (JsonElement pe : pa) {
            JsonObject po = pe.getAsJsonObject();
            String pname = po.get("name").getAsString();
            paramOrder.add(pname);
            String plabel =
                po.has("description")
                    ? shortLabel(po.get("description").getAsString())
                    : pname;
            paramLabels.put(pname, plabel);
          }
        }
        map.put(actionName, new ActionSchemaEntry(description, paramOrder, paramLabels));
      }
      return map;
    } catch (Exception ex) {
      return Map.of();
    }
  }

  /** First clause of a description, lowercased for mid-sentence use as a label. */
  private static String shortLabel(String description) {
    int comma = description.indexOf(',');
    String head = comma > 0 ? description.substring(0, comma) : description;
    head = head.trim();
    if (head.length() > SHORT_LABEL_HEAD_MAX_CHARS) {
      head = head.substring(0, SHORT_LABEL_TRUNCATE_CHARS) + "…";
    }
    return head.toLowerCase();
  }

  /** Metadata for one action from {@code action_schema.json}. */
  public record ActionSchemaEntry(
      String description,
      List<String> paramNamesInOrder,
      Map<String, String> paramLabels) {

    public ActionSchemaEntry {
      paramNamesInOrder = List.copyOf(paramNamesInOrder);
      paramLabels = Map.copyOf(paramLabels);
    }

    String paramLabel(String name) {
      return paramLabels.getOrDefault(name, name);
    }
  }

  /** Loads the default classpath action schema; exposed for tests that build custom formatters. */
  public static Map<String, ActionSchemaEntry> loadDefaultActionSchema() {
    return loadSchema(DEFAULT_SCHEMA);
  }

  public record FormattedGame(
      SequencedMap<String, List<String>> phases, Map<String, List<String>> procedures) {}
}
