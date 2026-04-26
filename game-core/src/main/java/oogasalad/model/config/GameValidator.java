package oogasalad.model.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.Phase;
import oogasalad.model.authoring.Procedure;
import oogasalad.model.authoring.Step;
import oogasalad.model.authoring.ZoneDefinition;

/**
 * Validates a {@link GameDefinition} for structural correctness. Reports warnings and errors that
 * would otherwise only surface at runtime.
 *
 * @author Michael Lei
 * @author Andrew Li
 */
public class GameValidator {

  private static final Pattern ZONE_REF_PATTERN =
      Pattern.compile("^([a-zA-Z_][a-zA-Z0-9_]*)(?:_\\$.*)?$");

  private static final String ERROR_PREFIX = "[ERROR]";

  private final Set<String> knownActions;
  private final Set<String> knownFunctions;

  public GameValidator() {
    this.knownActions = loadSchemaKeys("/schemas/action_schema.json");
    this.knownFunctions = loadSchemaKeys("/schemas/function_catalog.json");
    knownFunctions.removeIf(k -> k.startsWith("_"));
  }

  /** True if any issue string is an error (starts with {@code [ERROR]}). */
  public static boolean hasErrors(List<String> issues) {
    return issues.stream().anyMatch(i -> i.startsWith(ERROR_PREFIX));
  }

  /**
   * Logs validation messages: {@link Level#SEVERE} for errors, {@link Level#WARNING} for warnings.
   *
   * @param log logger to write to (e.g. {@code Logger.getLogger(MyClass.class.getName())})
   * @param resourceLabel file path or label shown in log lines
   */
  public void validateAndLog(Logger log, String resourceLabel, GameDefinition definition) {
    for (String issue : validate(definition)) {
      Level level = issue.startsWith(ERROR_PREFIX) ? Level.SEVERE : Level.WARNING;
      log.log(level, "{0}: {1}", new Object[] {resourceLabel, issue});
    }
  }

  /**
   * Validates a game definition and returns a list of diagnostic messages. Each message is prefixed
   * with {@code [ERROR]} or {@code [WARN]}.
   */
  public List<String> validate(GameDefinition definition) {
    List<String> issues = new ArrayList<>();
    Set<String> reachableProcedures = collectReachableProcedureNames(definition);

    validateMeta(definition, issues);
    validatePhaseOrder(definition, issues);
    validatePhases(definition, issues);
    validateProcedures(definition, reachableProcedures, issues);
    validateZones(definition, issues);
    validatePlayers(definition, issues);
    validatePools(definition, reachableProcedures, issues);

    return issues;
  }

  private void validateMeta(GameDefinition def, List<String> issues) {
    if (def.meta() == null) {
      issues.add("[WARN] Missing 'meta' section — game will have no display name or description");
    } else {
      if (def.meta().name() == null || def.meta().name().isBlank()) {
        issues.add("[WARN] meta.name is blank");
      }
      if (def.meta().minPlayers() < 1) {
        issues.add("[ERROR] meta.minPlayers must be >= 1, got " + def.meta().minPlayers());
      }
      if (def.meta().maxPlayers() < def.meta().minPlayers()) {
        issues.add(
            "[ERROR] meta.maxPlayers ("
                + def.meta().maxPlayers()
                + ") < meta.minPlayers ("
                + def.meta().minPlayers()
                + ")");
      }
    }
  }

  private void validatePhaseOrder(GameDefinition def, List<String> issues) {
    if (def.phaseOrder() == null || def.phaseOrder().isEmpty()) {
      issues.add("[ERROR] phaseOrder is empty — no phases to execute");
      return;
    }
    for (String phaseName : def.phaseOrder()) {
      if (!def.phases().containsKey(phaseName)) {
        issues.add(
            "[ERROR] phaseOrder references undefined phase '" + phaseName + "'");
      }
    }
    for (String phaseName : def.phases().keySet()) {
      if (!def.phaseOrder().contains(phaseName)) {
        issues.add(
            "[WARN] Phase '"
                + phaseName
                + "' is defined but not listed in phaseOrder");
      }
    }
  }

  private void validatePhases(GameDefinition def, List<String> issues) {
    Set<String> zoneIds = collectZoneIds(def);
    for (Map.Entry<String, Phase> entry : def.phases().entrySet()) {
      String ctx = "phase '" + entry.getKey() + "'";
      validateSteps(entry.getValue().steps(), ctx, def, zoneIds, issues);
    }
  }

  private void validateProcedures(
      GameDefinition def, Set<String> reachableProcedures, List<String> issues) {
    Set<String> zoneIds = collectZoneIds(def);
    if (def.procedures() != null) {
      for (Map.Entry<String, Procedure> entry : def.procedures().entrySet()) {
        if (!reachableProcedures.contains(entry.getKey())) {
          continue;
        }
        String ctx = "procedure '" + entry.getKey() + "'";
        validateSteps(entry.getValue().steps(), ctx, def, zoneIds, issues);
      }
    }
  }

  /**
   * Procedures reachable from {@code phaseOrder} (including via {@code gotoPhase} and nested
   * {@code call}). Uncalled merged builtins are omitted so they do not trigger zone/pool warnings.
   */
  private Set<String> collectReachableProcedureNames(GameDefinition def) {
    Set<String> reachable = new HashSet<>();
    Set<String> enteredPhases = new HashSet<>();
    Set<String> enteredProcedures = new HashSet<>();
    if (def.phaseOrder() == null || def.phases() == null) {
      return reachable;
    }
    for (String phaseName : def.phaseOrder()) {
      enterPhase(phaseName, def, reachable, enteredPhases, enteredProcedures);
    }
    return reachable;
  }

  private void enterPhase(
      String phaseName,
      GameDefinition def,
      Set<String> reachableProcedures,
      Set<String> enteredPhases,
      Set<String> enteredProcedures) {
    if (phaseName == null || def.phases() == null) {
      return;
    }
    Phase phase = def.phases().get(phaseName);
    if (phase == null) {
      return;
    }
    if (!enteredPhases.add(phaseName)) {
      return;
    }
    walkStepsForProcedureReachability(
        phase.steps(), def, reachableProcedures, enteredPhases, enteredProcedures);
  }

  private void enterProcedure(
      String procedureName,
      GameDefinition def,
      Set<String> reachableProcedures,
      Set<String> enteredPhases,
      Set<String> enteredProcedures) {
    if (procedureName == null || def.procedures() == null) {
      return;
    }
    Procedure proc = def.procedures().get(procedureName);
    reachableProcedures.add(procedureName);
    if (proc == null) {
      return;
    }
    if (!enteredProcedures.add(procedureName)) {
      return;
    }
    walkStepsForProcedureReachability(
        proc.steps(), def, reachableProcedures, enteredPhases, enteredProcedures);
  }

  private void walkStepsForProcedureReachability(
      List<Step> steps,
      GameDefinition def,
      Set<String> reachableProcedures,
      Set<String> enteredPhases,
      Set<String> enteredProcedures) {
    if (steps == null) {
      return;
    }
    Deque<List<Step>> stack = new ArrayDeque<>();
    stack.push(steps);
    while (!stack.isEmpty()) {
      List<Step> list = stack.pop();
      for (Step step : list) {
        switch (step) {
          case Step.Action a -> {
            if ("gotoPhase".equals(a.action())) {
              Object phase = a.params().get("phase");
              if (phase instanceof String s && !s.startsWith("$")) {
                enterPhase(s, def, reachableProcedures, enteredPhases, enteredProcedures);
              }
            }
          }
          case Step.Call c -> enterProcedure(
              c.procedure(), def, reachableProcedures, enteredPhases, enteredProcedures);
          case Step.ForEach f -> stack.push(f.steps());
          case Step.If i -> {
            stack.push(i.elseSteps());
            stack.push(i.thenSteps());
          }
          case Step.While w -> stack.push(w.steps());
        }
      }
    }
  }

  private void validateSteps(
      List<Step> steps, String context, GameDefinition def, Set<String> zoneIds,
      List<String> issues) {
    if (steps == null) {
      return;
    }
    for (Step step : steps) {
      switch (step) {
        case Step.Action a -> validateAction(a, context, def, zoneIds, issues);
        case Step.ForEach f -> {
          validateSteps(f.steps(), context + " > forEach", def, zoneIds, issues);
        }
        case Step.If i -> {
          validateSteps(i.thenSteps(), context + " > if/then", def, zoneIds, issues);
          validateSteps(i.elseSteps(), context + " > if/else", def, zoneIds, issues);
        }
        case Step.While w -> {
          validateSteps(w.steps(), context + " > while", def, zoneIds, issues);
        }
        case Step.Call c -> {
          if (def.procedures() == null || !def.procedures().containsKey(c.procedure())) {
            issues.add(
                "[ERROR] "
                    + context
                    + " calls undefined procedure '"
                    + c.procedure()
                    + "'");
          }
        }
      }
    }
  }

  private void validateAction(
      Step.Action action, String context, GameDefinition def, Set<String> zoneIds,
      List<String> issues) {
    String name = action.action();
    if (!knownActions.contains(name)) {
      issues.add("[ERROR] " + context + " uses unknown action '" + name + "'");
      return;
    }

    Map<String, Object> params = action.params();
    switch (name) {
      case "gotoPhase" -> {
        Object phase = params.get("phase");
        if (phase instanceof String s && !s.startsWith("$") && !def.phases().containsKey(s)) {
          issues.add(
              "[ERROR] " + context + " gotoPhase references undefined phase '" + s + "'");
        }
      }
      case "deal", "move", "moveMatching", "drawRandom" -> {
        validateZoneRef(params.get("from"), "from", context + " " + name, zoneIds, issues);
        validateZoneRef(params.get("to"), "to", context + " " + name, zoneIds, issues);
      }
      case "flip", "flipAll", "shuffle" -> {
        validateZoneRef(params.get("zone"), "zone", context + " " + name, zoneIds, issues);
      }
      case "buildDeck" -> {
        Object deckId = params.get("deck");
        if (deckId instanceof String s && def.decks() != null && !def.decks().containsKey(s)) {
          issues.add(
              "[ERROR] " + context + " buildDeck references undefined deck '" + s + "'");
        }
        validateZoneRef(params.get("zone"), "zone", context + " " + name, zoneIds, issues);
      }
      case "depositToPool", "awardPool", "resetPool", "collectBetsToPool" -> {
        Object pool = params.get("pool");
        if (pool instanceof String s && def.pools() != null && !def.pools().containsKey(s)) {
          issues.add("[WARN] " + context + " " + name + " references undefined pool '" + s + "'");
        }
      }
      default -> {
        // Other actions don't need structural validation
      }
    }
  }

  private void validateZoneRef(
      Object ref, String paramName, String context, Set<String> zoneIds, List<String> issues) {
    if (ref == null) {
      return;
    }
    String s = String.valueOf(ref);
    if (s.contains("$")) {
      Matcher m = ZONE_REF_PATTERN.matcher(s);
      if (m.matches()) {
        String base = m.group(1);
        if (!zoneIds.contains(base) && !zoneIds.contains(s)) {
          issues.add(
              "[WARN] "
                  + context
                  + " "
                  + paramName
                  + " references zone '"
                  + s
                  + "' — base '"
                  + base
                  + "' not found in zone definitions");
        }
      }
    } else {
      if (!zoneIds.contains(s)) {
        issues.add(
            "[WARN] " + context + " " + paramName + " references undefined zone '" + s + "'");
      }
    }
  }

  private void validateZones(GameDefinition def, List<String> issues) {
    if (def.zones() == null || def.zones().isEmpty()) {
      issues.add("[WARN] No zones defined");
      return;
    }
    for (Map.Entry<String, ZoneDefinition> entry : def.zones().entrySet()) {
      ZoneDefinition zd = entry.getValue();
      if (zd.id() == null || !zd.id().equals(entry.getKey())) {
        issues.add(
            "[WARN] Zone key '"
                + entry.getKey()
                + "' does not match zone id '"
                + zd.id()
                + "'");
      }
    }
  }

  private void validatePlayers(GameDefinition def, List<String> issues) {
    if (def.players() == null || def.players().isEmpty()) {
      issues.add("[WARN] No players defined");
    }
    if (def.playerTemplate() == null) {
      issues.add("[WARN] No playerTemplate — human players cannot be dynamically added");
    }
  }

  private void validatePools(
      GameDefinition def, Set<String> reachableProcedures, List<String> issues) {
    boolean usesPoolActions =
        containsPoolAction(def.phases())
            || (def.procedures() != null
                && containsPoolActionInProcedures(def.procedures(), reachableProcedures));
    if (usesPoolActions && (def.pools() == null || def.pools().isEmpty())) {
      issues.add(
          "[WARN] Game uses pool actions (depositToPool, awardPool, etc.) "
              + "but no pools are defined");
    }
  }

  private boolean containsPoolAction(Map<String, Phase> phases) {
    for (Phase phase : phases.values()) {
      if (stepsContainPoolAction(phase.steps())) {
        return true;
      }
    }
    return false;
  }

  private boolean containsPoolActionInProcedures(
      Map<String, Procedure> procs, Set<String> reachableProcedureNames) {
    for (Map.Entry<String, Procedure> e : procs.entrySet()) {
      if (!reachableProcedureNames.contains(e.getKey())) {
        continue;
      }
      if (stepsContainPoolAction(e.getValue().steps())) {
        return true;
      }
    }
    return false;
  }

  private boolean stepsContainPoolAction(List<Step> steps) {
    if (steps == null) {
      return false;
    }
    for (Step step : steps) {
      switch (step) {
        case Step.Action a -> {
          if (Set.of("depositToPool", "awardPool", "resetPool", "collectBetsToPool")
              .contains(a.action())) {
            return true;
          }
        }
        case Step.ForEach f -> {
          if (stepsContainPoolAction(f.steps())) {
            return true;
          }
        }
        case Step.If i -> {
          if (stepsContainPoolAction(i.thenSteps()) || stepsContainPoolAction(i.elseSteps())) {
            return true;
          }
        }
        case Step.While w -> {
          if (stepsContainPoolAction(w.steps())) {
            return true;
          }
        }
        case Step.Call _ -> {
        }
      }
    }
    return false;
  }

  private Set<String> collectZoneIds(GameDefinition def) {
    Set<String> ids = new HashSet<>();
    if (def.zones() != null) {
      ids.addAll(def.zones().keySet());
    }
    return ids;
  }

  private Set<String> loadSchemaKeys(String resourcePath) {
    Set<String> keys = new HashSet<>();
    InputStream is = getClass().getResourceAsStream(resourcePath);
    if (is == null) {
      return keys;
    }
    try (var reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
      JsonObject obj = JsonParser.parseReader(reader).getAsJsonObject();
      for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
        keys.add(entry.getKey());
      }
    } catch (Exception e) {
      // Schema files are optional for validation
    }
    return keys;
  }
}
