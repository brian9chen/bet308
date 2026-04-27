package oogasalad.view.authoring.expression;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Loads the condition subject registry from {@code /schemas/condition_subjects.json}: friendly
 * labels and left-hand expression templates for the visual condition builder, plus operator labels
 * that map to {@link oogasalad.model.interpreter.ExpressionEvaluator} comparison and function
 * syntax.
 *
 * @author Carrie Hang
 */
public final class ConditionSubjectCatalog {

  private static final String RESOURCE = "/schemas/condition_subjects.json";

  private final List<ConditionOperator> operators;
  private final List<ConditionSubject> subjects;

  private ConditionSubjectCatalog(List<ConditionOperator> operators, List<ConditionSubject> subjects) {
    this.operators = List.copyOf(operators);
    this.subjects = List.copyOf(subjects);
  }

  /**
   * Loads the default catalog from the classpath. On parse failure returns empty operators and
   * subjects so the UI can fall back to raw mode only.
   */
  public static ConditionSubjectCatalog loadDefault() {
    InputStream is = ConditionSubjectCatalog.class.getResourceAsStream(RESOURCE);
    if (is == null) {
      return new ConditionSubjectCatalog(List.of(), List.of());
    }
    try (var reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
      JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
      List<ConditionOperator> ops = parseOperators(root);
      List<ConditionSubject> subs = parseSubjects(root);
      return new ConditionSubjectCatalog(ops, subs);
    } catch (Exception e) {
      return new ConditionSubjectCatalog(List.of(), List.of());
    }
  }

  private static List<ConditionOperator> parseOperators(JsonObject root) {
    List<ConditionOperator> list = new ArrayList<>();
    if (!root.has("operators") || !root.get("operators").isJsonArray()) {
      return list;
    }
    for (JsonElement el : root.getAsJsonArray("operators")) {
      if (!el.isJsonObject()) {
        continue;
      }
      JsonObject o = el.getAsJsonObject();
      if (!o.has("id") || !o.has("label") || !o.has("token")) {
        continue;
      }
      list.add(new ConditionOperator(
          o.get("id").getAsString(),
          o.get("label").getAsString(),
          o.get("token").getAsString()));
    }
    return list;
  }

  private static List<ConditionSubject> parseSubjects(JsonObject root) {
    List<ConditionSubject> list = new ArrayList<>();
    if (!root.has("subjects") || !root.get("subjects").isJsonArray()) {
      return list;
    }
    for (JsonElement el : root.getAsJsonArray("subjects")) {
      if (!el.isJsonObject()) {
        continue;
      }
      JsonObject o = el.getAsJsonObject();
      if (!o.has("id") || !o.has("label") || !o.has("leftTemplate") || !o.has("valueKind")) {
        continue;
      }
      List<ConditionSlot> slots = new ArrayList<>();
      if (o.has("slots") && o.get("slots").isJsonArray()) {
        for (JsonElement se : o.getAsJsonArray("slots")) {
          if (!se.isJsonObject()) {
            continue;
          }
          JsonObject so = se.getAsJsonObject();
          if (!so.has("name") || !so.has("kind")) {
            continue;
          }
          List<String> values = new ArrayList<>();
          if (so.has("values") && so.get("values").isJsonArray()) {
            for (JsonElement ve : so.getAsJsonArray("values")) {
              values.add(ve.getAsString());
            }
          }
          slots.add(new ConditionSlot(so.get("name").getAsString(), so.get("kind").getAsString(),
              List.copyOf(values)));
        }
      }
      list.add(new ConditionSubject(
          o.get("id").getAsString(),
          o.get("label").getAsString(),
          o.get("leftTemplate").getAsString(),
          slots,
          o.get("valueKind").getAsString()));
    }
    return list;
  }

  public List<ConditionOperator> operators() {
    return operators;
  }

  public List<ConditionSubject> subjects() {
    return subjects;
  }

  public Optional<ConditionSubject> subjectById(String id) {
    if (id == null) {
      return Optional.empty();
    }
    for (ConditionSubject s : subjects) {
      if (id.equals(s.id())) {
        return Optional.of(s);
      }
    }
    return Optional.empty();
  }

  public Optional<ConditionOperator> operatorById(String id) {
    if (id == null) {
      return Optional.empty();
    }
    for (ConditionOperator o : operators) {
      if (id.equals(o.id())) {
        return Optional.of(o);
      }
    }
    return Optional.empty();
  }

  public Optional<ConditionOperator> operatorByToken(String token) {
    if (token == null) {
      return Optional.empty();
    }
    for (ConditionOperator o : operators) {
      if (token.equals(o.token())) {
        return Optional.of(o);
      }
    }
    return Optional.empty();
  }

  /** Comparison / logical operator label for the UI (e.g. {@code is greater than} → {@code >}). */
  public record ConditionOperator(String id, String label, String token) {}

  /**
   * Slot for filling placeholders {@code {name}} in {@link ConditionSubject#leftTemplate()}.
   * {@code kind} is one of: {@code zone}, {@code pool}, {@code enum} (use {@code values}),
   * or other kinds added by the registry.
   */
  public record ConditionSlot(String name, String kind, List<String> values) {

    public ConditionSlot {
      values = values == null ? List.of() : List.copyOf(values);
    }
  }

  /**
   * One row's "subject": display label, template for the left-hand side of a comparison, optional
   * slots, and {@code valueKind} for the right-hand control ({@code number}, {@code gameParam},
   * {@code variable}, {@code string}, etc.).
   */
  public record ConditionSubject(
      String id,
      String label,
      String leftTemplate,
      List<ConditionSlot> slots,
      String valueKind) {

    public ConditionSubject {
      slots = slots == null ? List.of() : List.copyOf(slots);
    }

    /**
     * Substitutes {@code {slotName}} placeholders with single-quoted expression literals. Zone and
     * pool ids are sanitized to avoid breaking quoted strings.
     */
    public String expandLeft(Map<String, String> slotValues) {
      String result = leftTemplate;
      for (ConditionSlot slot : slots) {
        String raw = slotValues != null ? slotValues.getOrDefault(slot.name(), "") : "";
        String quoted = "'" + sanitizeQuotedContent(raw) + "'";
        result = result.replace("{" + slot.name() + "}", quoted);
      }
      return result;
    }

    private static String sanitizeQuotedContent(String raw) {
      if (raw == null) {
        return "";
      }
      return raw.replace("'", "");
    }
  }
}
