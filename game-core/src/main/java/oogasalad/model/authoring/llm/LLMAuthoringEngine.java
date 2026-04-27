package oogasalad.model.authoring.llm;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import oogasalad.model.ai.llm.LLMClient;
import oogasalad.model.ai.llm.LLMClient.LLMException;
import oogasalad.model.ai.llm.LLMOptions;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.model.config.GameValidator;

/**
 * Orchestrates LLM-assisted game authoring: prompt → LLM → extract JSON → write draft file →
 * load via {@link GameDefinitionLoader} → validate via {@link GameValidator}. If validation
 * reports errors, performs one repair round-trip before giving up.
 *
 * <p>Does not touch the UI and does not dictate threading — callers should run
 * {@link #generate(AuthoringRequest)} on a background thread (it makes blocking network calls).
 *
 * @author Michael Lei
 */
public class LLMAuthoringEngine {

  private static final DateTimeFormatter FILE_TIMESTAMP =
      DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
  private static final String DRAFT_FILE_PREFIX = "llm-draft-";
  private static final String DRAFT_FILE_SUFFIX = ".json";
  /** Upper bound for linear {@code -1}, {@code -2}, … suffix probe when a draft filename exists. */
  private static final int UNIQUE_PATH_SUFFIX_PROBE_MAX = 1000;

  private final LLMClient llmClient;
  private final AuthoringPromptBuilder promptBuilder;
  private final Path draftDirectory;
  private final LLMOptions options;

  /**
   * @param llmClient      shared LLM client (e.g. the project's {@code OpenAIClient})
   * @param promptBuilder  builds the system/user messages
   * @param draftDirectory where generated drafts are written (created on first use)
   * @param options        sampling overrides (pass a non-default max_tokens here — the authoring
   *                       prompt is large and benefits from a higher cap)
   */
  public LLMAuthoringEngine(
      LLMClient llmClient,
      AuthoringPromptBuilder promptBuilder,
      Path draftDirectory,
      LLMOptions options) {
    this.llmClient = Objects.requireNonNull(llmClient, "llmClient");
    this.promptBuilder = Objects.requireNonNull(promptBuilder, "promptBuilder");
    this.draftDirectory = Objects.requireNonNull(draftDirectory, "draftDirectory");
    this.options = options == null ? LLMOptions.defaults() : options;
  }

  /**
   * Same as {@link #generate(AuthoringRequest, Consumer)} with no stream listener.
   */
  public AuthoringResult generate(AuthoringRequest request) throws LLMAuthoringException {
    return generate(request, null);
  }

  /**
   * Runs validation/repair as {@link #generate(AuthoringRequest)}. When {@link LLMOptions#stream()}
   * is {@code true}, uses SSE streaming and invokes {@code onStreamDelta} with each text
   * fragment from the model (typically on a background thread — UI code should use
   * {@code Platform.runLater}).
   *
   * @param onStreamDelta optional; receives incremental assistant text when streaming is enabled
   */
  public AuthoringResult generate(AuthoringRequest request, Consumer<String> onStreamDelta)
      throws LLMAuthoringException {
    Objects.requireNonNull(request, "request");

    boolean useStream = Boolean.TRUE.equals(options.stream());
    String systemMessage = promptBuilder.systemMessage(useStream);
    String userMessage = promptBuilder.userMessage(request);

    String rawResponse =
        useStream
            ? callLlmStreaming(systemMessage, userMessage, onStreamDelta)
            : callLlm(systemMessage, userMessage);
    String json = extractJsonObject(rawResponse);

    Path draftPath = writeDraft(json);
    GameDefinition definition = loadDefinition(draftPath);
    List<String> issues = new GameValidator().validate(definition);

    if (GameValidator.hasErrors(issues)) {
      String repairUser = promptBuilder.repairUserMessage(json, issues);
      String repairedRaw = callLlm(promptBuilder.systemMessage(false), repairUser);
      String repairedJson = extractJsonObject(repairedRaw);
      draftPath = writeDraft(repairedJson);
      definition = loadDefinition(draftPath);
      issues = new GameValidator().validate(definition);
      if (GameValidator.hasErrors(issues)) {
        throw new LLMAuthoringException(
            "LLM output still has validation errors after one repair attempt:\n"
                + String.join("\n", issues));
      }
    }

    return new AuthoringResult(definition, draftPath, issues);
  }

  private String callLlm(String systemMessage, String userMessage) throws LLMAuthoringException {
    try {
      return llmClient.complete(systemMessage, userMessage, options);
    } catch (LLMException e) {
      throw new LLMAuthoringException("LLM request failed: " + e.getMessage(), e);
    }
  }

  private String callLlmStreaming(
      String systemMessage, String userMessage, Consumer<String> onStreamDelta)
      throws LLMAuthoringException {
    try {
      StringBuilder acc = new StringBuilder();
      llmClient.completeStreaming(
          systemMessage,
          userMessage,
          options,
          chunk -> {
            acc.append(chunk);
            if (onStreamDelta != null) {
              onStreamDelta.accept(chunk);
            }
          });
      return acc.toString();
    } catch (LLMException e) {
      throw new LLMAuthoringException("LLM request failed: " + e.getMessage(), e);
    }
  }

  private Path writeDraft(String json) throws LLMAuthoringException {
    try {
      Files.createDirectories(draftDirectory);
      String fileName =
          DRAFT_FILE_PREFIX + LocalDateTime.now().format(FILE_TIMESTAMP) + DRAFT_FILE_SUFFIX;
      Path path = uniquePath(draftDirectory.resolve(fileName));
      Files.writeString(path, json, StandardCharsets.UTF_8);
      return path;
    } catch (IOException e) {
      throw new LLMAuthoringException("Failed to write draft JSON: " + e.getMessage(), e);
    }
  }

  private GameDefinition loadDefinition(Path path) throws LLMAuthoringException {
    try {
      return new GameDefinitionLoader().load(path);
    } catch (IOException | RuntimeException e) {
      throw new LLMAuthoringException(
          "LLM output is not a loadable game definition: " + e.getMessage(), e);
    }
  }

  /**
   * Two generations in the same second would collide; add a numeric suffix until the path is
   * unused. Caller is single-threaded so a short linear probe is fine.
   */
  private static Path uniquePath(Path candidate) {
    if (!Files.exists(candidate)) {
      return candidate;
    }
    String name = candidate.getFileName().toString();
    int dot = name.lastIndexOf('.');
    String stem = dot >= 0 ? name.substring(0, dot) : name;
    String ext = dot >= 0 ? name.substring(dot) : "";
    for (int i = 1; i < UNIQUE_PATH_SUFFIX_PROBE_MAX; i++) {
      Path p = candidate.resolveSibling(stem + "-" + i + ext);
      if (!Files.exists(p)) {
        return p;
      }
    }
    return candidate;
  }

  /**
   * Locates the first top-level JSON object in the response, tolerating markdown code fences or
   * preface prose. Uses brace-matching that ignores braces inside string literals.
   */
  static String extractJsonObject(String response) throws LLMAuthoringException {
    if (response == null) {
      throw new LLMAuthoringException("LLM returned an empty response");
    }
    String s = response.trim();
    final String streamingMarker = "FINAL_JSON:";
    int markerIdx = s.indexOf(streamingMarker);
    if (markerIdx >= 0) {
      s = s.substring(markerIdx + streamingMarker.length()).trim();
    }
    int start = s.indexOf('{');
    if (start < 0) {
      throw new LLMAuthoringException("LLM response contained no JSON object: " + s);
    }
    int depth = 0;
    boolean inString = false;
    boolean escaped = false;
    for (int i = start; i < s.length(); i++) {
      char c = s.charAt(i);
      if (inString) {
        if (escaped) {
          escaped = false;
        } else if (c == '\\') {
          escaped = true;
        } else if (c == '"') {
          inString = false;
        }
        continue;
      }
      if (c == '"') {
        inString = true;
      } else if (c == '{') {
        depth++;
      } else if (c == '}') {
        depth--;
        if (depth == 0) {
          return s.substring(start, i + 1);
        }
      }
    }
    throw new LLMAuthoringException("LLM response had unclosed JSON object");
  }
}
