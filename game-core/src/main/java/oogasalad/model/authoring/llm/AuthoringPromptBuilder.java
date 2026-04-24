package oogasalad.model.authoring.llm;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Builds the (system, user) message pair for {@link LLMAuthoringEngine}. The system message
 * grounds the model in our game JSON format — action catalog, built-in procedures, and one
 * full example game as a few-shot anchor. The user message is either a from-scratch prompt or
 * a variation prompt with the base game's JSON inlined.
 *
 * <p>An {@code exampleGameJson} is optional: callers pass a minified example (e.g. blackjack)
 * to improve output quality, or {@code null} to skip the example section. Action/procedure
 * catalogs are loaded from classpath and always present.
 *
 * @author Michael Lei
 */
public class AuthoringPromptBuilder {

  private static final String ACTION_SCHEMA_RESOURCE = "/schemas/action_schema.json";
  private static final String BUILTINS_RESOURCE = "/procedures/builtins.json";

  private final String exampleGameJson;
  private final String actionCatalogJson;
  private final String builtinProcedureNames;

  public AuthoringPromptBuilder(String exampleGameJson) {
    this.exampleGameJson = exampleGameJson;
    this.actionCatalogJson = loadClasspathText(ACTION_SCHEMA_RESOURCE);
    this.builtinProcedureNames = String.join(", ", loadTopLevelKeys(BUILTINS_RESOURCE));
  }

  /**
   * @param streaming when {@code true}, instructs the model to emit {@code THINK:} lines and a
   *                  {@code FINAL_JSON:} marker before the game JSON (for SSE streaming); when
   *                  {@code false}, the model must output JSON only (default authoring).
   */
  public String systemMessage(boolean streaming) {
    StringBuilder sb = new StringBuilder();
    if (streaming) {
      sb.append("You are a game designer generating a complete JSON definition for the ")
          .append("Bet308 declarative card-game engine. You will stream your output.\n\n")
          .append("Streaming format (strict):\n")
          .append("- First, write short reasoning lines. Each line must start with \"THINK: \" ")
          .append("followed by plain text. Do not use markdown or code fences in THINK lines.\n")
          .append("- When the game JSON is ready, output exactly one line containing only: ")
          .append("FINAL_JSON:\n")
          .append("- Immediately after that line, output exactly one JSON object (the full game ")
          .append("definition). No text after the closing brace.\n\n");
    } else {
      sb.append("You are a game designer generating a complete JSON definition for the ")
          .append("Bet308 declarative card-game engine. Your ONLY output must be a single valid ")
          .append("JSON object — no prose, no explanations, no markdown fences.\n\n");
    }

    sb.append("Required top-level fields: meta, deckSource, rankValues, decks, zones, players, ")
        .append("playerTemplate, params, phaseOrder, phases. Optional: cardTypes, cardEffects, ")
        .append("turnStructure, aiStrategy, procedures, pools, authoringZoneLayout.\n\n");

    sb.append("Step types (the `type` field inside a steps array): action, if, forEach, while, ")
        .append("call. An `action` step has an `action` field whose value MUST be one of the ")
        .append("actions in the catalog below. A `call` step has a `procedure` field whose ")
        .append("value may be any procedure you define in `procedures` OR a built-in name: ")
        .append(builtinProcedureNames).append(".\n\n");

    sb.append("Action catalog (JSON: each key is a valid action name, each value describes its ")
        .append("parameters). You MUST only use actions from this catalog:\n\n");
    sb.append(actionCatalogJson).append("\n\n");

    if (exampleGameJson != null && !exampleGameJson.isBlank()) {
      sb.append("Here is a complete working example game to mirror for structure and style:\n\n");
      sb.append(exampleGameJson).append("\n\n");
    }

    if (streaming) {
      sb.append("Hard rules:\n")
          .append("1. Follow the THINK / FINAL_JSON / JSON structure above.\n")
          .append("2. Use only action names from the catalog above.\n")
          .append("3. Every phase listed in phaseOrder must be defined in phases.\n")
          .append("4. Every zone referenced by an action must exist in zones.\n")
          .append("5. meta.minPlayers >= 1 and meta.maxPlayers >= meta.minPlayers.\n");
    } else {
      sb.append("Hard rules:\n")
          .append("1. Output exactly one JSON object. No surrounding text. No code fences.\n")
          .append("2. Use only action names from the catalog above.\n")
          .append("3. Every phase listed in phaseOrder must be defined in phases.\n")
          .append("4. Every zone referenced by an action must exist in zones.\n")
          .append("5. meta.minPlayers >= 1 and meta.maxPlayers >= meta.minPlayers.\n");
    }

    return sb.toString();
  }

  public String systemMessage() {
    return systemMessage(false);
  }

  public String userMessage(AuthoringRequest req) {
    if (req.hasBaseGame()) {
      return "Here is an existing working game JSON:\n\n"
          + req.baseGameJson()
          + "\n\nCreate a variation of this game according to the following request. Keep the "
          + "overall structure but modify whatever is needed to satisfy the request:\n\n"
          + req.userPrompt();
    }
    return "Design a new game from scratch according to the following request:\n\n"
        + req.userPrompt();
  }

  public String repairUserMessage(String priorJson, List<String> validationIssues) {
    StringBuilder sb = new StringBuilder();
    sb.append("Your previous JSON had these validation problems:\n\n");
    for (String issue : validationIssues) {
      sb.append("- ").append(issue).append("\n");
    }
    sb.append("\nYour previous JSON was:\n\n").append(priorJson).append("\n\n");
    sb.append("Return a corrected complete JSON object only. No prose, no markdown fences.");
    return sb.toString();
  }

  private static String loadClasspathText(String resource) {
    try (InputStream in = AuthoringPromptBuilder.class.getResourceAsStream(resource)) {
      if (in == null) {
        return "{}";
      }
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (Exception e) {
      return "{}";
    }
  }

  private static List<String> loadTopLevelKeys(String resource) {
    List<String> keys = new ArrayList<>();
    try (InputStream in = AuthoringPromptBuilder.class.getResourceAsStream(resource)) {
      if (in == null) {
        return keys;
      }
      JsonObject obj =
          JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
              .getAsJsonObject();
      for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
        keys.add(entry.getKey());
      }
    } catch (Exception e) {
      // Resource missing or malformed — return empty so the prompt still builds.
    }
    return keys;
  }
}
