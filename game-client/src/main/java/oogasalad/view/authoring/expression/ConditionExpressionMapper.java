package oogasalad.view.authoring.expression;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Emits boolean condition strings from structured rows (subject + slots + operator + value) and
 * best-effort parses existing strings back into rows using {@link ConditionSubjectCatalog}.
 * Formatting rules for the right-hand side match {@link ConditionBuilderPanel} behavior.
 *
 * @author Carrie Hang
 */
public final class ConditionExpressionMapper {

  private static final String DEFAULT_EQUALITY_OPERATOR_TOKEN = "==";

  private static final Pattern COMPARISON =
      Pattern.compile("^\\s*(.+?)\\s*(==|!=|>=|<=|>|<)\\s*(.+?)\\s*$");
  private static final Pattern CONNECTOR = Pattern.compile("&&|\\|\\|");
  private static final Pattern CLAUSE_SPLIT = Pattern.compile("\\s*(?:&&|\\|\\|)\\s*");

  private final ConditionSubjectCatalog catalog;

  public ConditionExpressionMapper(ConditionSubjectCatalog catalog) {
    this.catalog = catalog != null ? catalog : ConditionSubjectCatalog.loadDefault();
  }

  /**
   * Builds a compound expression joined by {@code &&} / {@code ||} from row models. Uses
   * {@link #formatRightSide(String)} for each right operand.
   */
  public String emit(List<ConditionRowModel> rows) {
    if (rows == null || rows.isEmpty()) {
      return "";
    }
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < rows.size(); i++) {
      ConditionRowModel r = rows.get(i);
      if (i > 0) {
        String conn = r.connector();
        if (conn != null && conn.contains("||")) {
          sb.append(" || ");
        } else {
          sb.append(" && ");
        }
      }
      String left = resolveLeft(r).trim();
      String op =
          r.operatorToken() != null ? r.operatorToken() : DEFAULT_EQUALITY_OPERATOR_TOKEN;
      String right = formatRightSide(r.rightRaw() != null ? r.rightRaw().trim() : "");
      sb.append(left).append(' ').append(op).append(' ').append(right);
    }
    return sb.toString();
  }

  private String resolveLeft(ConditionRowModel r) {
    if (r.subjectId() != null && !r.subjectId().isBlank()) {
      return catalog.subjectById(r.subjectId())
          .map(s -> s.expandLeft(r.slotValues()))
          .orElseGet(() -> r.customLeft() != null ? r.customLeft() : "");
    }
    return r.customLeft() != null ? r.customLeft() : "";
  }

  /**
   * Parses an expression into structured rows when every clause matches a catalog subject.
   * Otherwise returns empty (caller should use raw mode).
   */
  public Optional<List<ConditionRowModel>> parseStructured(String expression) {
    if (expression == null || expression.isBlank()) {
      return Optional.of(List.of(ConditionRowModel.empty()));
    }

    List<String> parts = parseClauses(expression);
    List<String> connectors = parseConnectorTokens(expression);

    List<ConditionRowModel> out = new ArrayList<>();
    for (int i = 0; i < parts.size(); i++) {
      String part = parts.get(i).trim();
      String conn = i > 0 && i - 1 < connectors.size() ? connectors.get(i - 1) : null;

      Matcher m = COMPARISON.matcher(part);
      if (!m.matches()) {
        return Optional.empty();
      }
      String left = m.group(1).trim();
      String op = m.group(2).trim();
      String right = unformatRightSide(m.group(3).trim());

      Optional<SubjectMatch> match = matchSubject(left);
      if (match.isEmpty()) {
        return Optional.empty();
      }
      SubjectMatch sm = match.get();
      out.add(new ConditionRowModel(conn, sm.subjectId(), sm.slotValues(), null, op, right));
    }

    if (out.isEmpty()) {
      return Optional.of(List.of(ConditionRowModel.empty()));
    }
    return Optional.of(List.copyOf(out));
  }

  private static List<String> parseClauses(String expression) {
    return List.of(CLAUSE_SPLIT.split(expression));
  }

  private static List<String> parseConnectorTokens(String expression) {
    List<String> connectors = new ArrayList<>();
    Matcher connectorMatcher = CONNECTOR.matcher(expression);
    while (connectorMatcher.find()) {
      connectors.add("||".equals(connectorMatcher.group()) ? "OR (||)" : "AND (&&)");
    }
    return connectors;
  }

  private Optional<SubjectMatch> matchSubject(String left) {
    for (ConditionSubjectCatalog.ConditionSubject sub : catalog.subjects()) {
      if (sub.slots().isEmpty()) {
        if (left.equals(sub.leftTemplate())) {
          return Optional.of(new SubjectMatch(sub.id(), Map.of()));
        }
        continue;
      }
      Optional<Map<String, String>> slots = extractSlots(sub, left);
      if (slots.isPresent()) {
        return Optional.of(new SubjectMatch(sub.id(), slots.get()));
      }
    }
    return Optional.empty();
  }

  private Optional<Map<String, String>> extractSlots(
      ConditionSubjectCatalog.ConditionSubject sub, String left) {
    String template = sub.leftTemplate();
    List<ConditionSubjectCatalog.ConditionSlot> slots = sub.slots();
    StringBuilder rx = new StringBuilder("^\\s*");
    int searchStart = 0;
    for (ConditionSubjectCatalog.ConditionSlot slot : slots) {
      String ph = "{" + slot.name() + "}";
      int i = template.indexOf(ph, searchStart);
      if (i < 0) {
        return Optional.empty();
      }
      rx.append(Pattern.quote(template.substring(searchStart, i)));
      rx.append("'([^']*)'");
      searchStart = i + ph.length();
    }
    rx.append(Pattern.quote(template.substring(searchStart)));
    rx.append("\\s*$");
    Pattern p = Pattern.compile(rx.toString());
    Matcher m = p.matcher(left);
    if (!m.matches()) {
      return Optional.empty();
    }
    Map<String, String> map = new LinkedHashMap<>();
    for (int g = 1; g <= m.groupCount(); g++) {
      String name = slots.get(g - 1).name();
      map.put(name, m.group(g));
    }
    return Optional.of(map);
  }

  private record SubjectMatch(String subjectId, Map<String, String> slotValues) {}

  /**
   * Strip surrounding single quotes from a parsed right-side value for display in controls.
   */
  public static String unformatRightSide(String raw) {
    if (raw.length() >= 2 && raw.startsWith("'") && raw.endsWith("'")) {
      return raw.substring(1, raw.length() - 1);
    }
    return raw;
  }

  /**
   * Format a right-hand value for use inside an expression (quotes for plain strings; pass through
   * numbers, booleans, {@code $} references, and already-quoted values).
   */
  public static String formatRightSide(String value) {
    if (value.isEmpty()) {
      return "''";
    }
    if ("true".equals(value) || "false".equals(value)) {
      return value;
    }
    if (value.startsWith("$") || value.startsWith("'")) {
      return value;
    }
    try {
      Double.parseDouble(value);
      return value;
    } catch (NumberFormatException ignored) {
      // Non-numeric string — quote it
    }
    return "'" + value + "'";
  }

  /**
   * One row in the visual condition builder: connector to previous row, optional catalog
   * {@code subjectId}, slot values for {@link ConditionSubjectCatalog.ConditionSubject#expandLeft},
   * optional {@code customLeft} when {@code subjectId} is null, comparison token, and raw
   * right-hand text before {@link #formatRightSide(String)}.
   */
  public record ConditionRowModel(
      String connector,
      String subjectId,
      Map<String, String> slotValues,
      String customLeft,
      String operatorToken,
      String rightRaw) {

    public ConditionRowModel {
      slotValues = slotValues == null ? Map.of() : Map.copyOf(slotValues);
    }

    public static ConditionRowModel empty() {
      return new ConditionRowModel(
          null, null, Map.of(), "", DEFAULT_EQUALITY_OPERATOR_TOKEN, "");
    }
  }
}
