package oogasalad.model.ai.llm;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;
import java.util.function.Consumer;
import oogasalad.net.HttpStatus;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * {@link LLMClient} implementation backed by an OpenAI-compatible Chat Completions API.
 * Defaults to Duke's LiteLLM proxy but works with any OpenAI-compatible endpoint.
 * Uses {@code java.net.http.HttpClient} — no extra dependencies needed.
 *
 * @author Brian Chen
 */
public class OpenAIClient implements LLMClient {

  private static final Logger LOG = LogManager.getLogger(OpenAIClient.class);

  private static final String DEFAULT_ENDPOINT =
      "https://litellm.oit.duke.edu/v1/chat/completions";
  private static final String DEFAULT_MODEL = "gpt-5-mini";
  private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(60);
  private static final int DEFAULT_MAX_TOKENS = 5000;
  private static final double DEFAULT_TEMPERATURE = 0.4;
  private static final int API_KEY_LOG_PREFIX_MAX_CHARS = 8;
  private static final int SSE_DATA_PREFIX_LENGTH = 6;

  private final String apiKey;
  private final String model;
  private final String endpoint;
  private final HttpClient httpClient;

  /**
   * @param apiKey API key (must not be null or blank)
   */
  public OpenAIClient(String apiKey) {
    this(apiKey, DEFAULT_MODEL, DEFAULT_ENDPOINT);
  }

  /**
   * @param apiKey   API key
   * @param model    model identifier (e.g. "gpt-4o-mini", "gpt-4o")
   * @param endpoint full URL for the chat completions endpoint
   */
  public OpenAIClient(String apiKey, String model, String endpoint) {
    this.apiKey = Objects.requireNonNull(apiKey, "apiKey");
    this.model = Objects.requireNonNull(model, "model");
    this.endpoint = Objects.requireNonNull(endpoint, "endpoint");
    this.httpClient = HttpClient.newBuilder().connectTimeout(DEFAULT_TIMEOUT).build();
    LOG.info("OpenAIClient initialized — endpoint={}, model={}, keyPrefix={}...",
        endpoint, model, apiKey.substring(0, Math.min(API_KEY_LOG_PREFIX_MAX_CHARS, apiKey.length())));
  }

  @Override
  public String complete(String prompt) throws LLMException {
    return complete(null, prompt);
  }

  @Override
  public String complete(String systemMessage, String userMessage) throws LLMException {
    return complete(systemMessage, userMessage, LLMOptions.defaults());
  }

  @Override
  public String complete(String systemMessage, String userMessage, LLMOptions options)
      throws LLMException {
    Objects.requireNonNull(userMessage, "userMessage");
    LLMOptions opts = options == null ? LLMOptions.defaults() : options;
    try {
      JsonObject requestBody = buildRequestBody(systemMessage, userMessage, opts);
      LOG.info("Sending LLM request to {} with model={}", endpoint, model);
      LOG.info("Request body:\n{}", requestBody);

      Duration requestTimeout = opts.timeoutSeconds() != null
          ? Duration.ofSeconds(opts.timeoutSeconds())
          : DEFAULT_TIMEOUT;

      HttpRequest request = HttpRequest.newBuilder()
          .uri(URI.create(endpoint))
          .header("Content-Type", "application/json")
          .header("Authorization", "Bearer " + apiKey)
          .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
          .timeout(requestTimeout)
          .build();

      HttpResponse<String> response =
          httpClient.send(request, HttpResponse.BodyHandlers.ofString());
      LOG.info("LLM response status: {}", response.statusCode());

      if (response.statusCode() != HttpStatus.OK) {
        LOG.error("LLM API error — status={}, body={}", response.statusCode(), response.body());
        throw new LLMException(
            "LLM API returned status " + response.statusCode() + ": " + response.body());
      }

      LOG.info("LLM raw response body: {}", response.body());
      String content = extractContent(response.body());
      LOG.info("LLM extracted content: '{}'", content);
      return content;
    } catch (LLMException e) {
      throw e;
    } catch (Exception e) {
      LOG.error("LLM API call failed with exception", e);
      throw new LLMException("LLM API call failed", e);
    }
  }

  @Override
  public void completeStreaming(
      String systemMessage, String userMessage, LLMOptions options, Consumer<String> onDelta)
      throws LLMException {
    Objects.requireNonNull(userMessage, "userMessage");
    LLMOptions opts = options == null ? LLMOptions.defaults() : options;
    try {
      JsonObject requestBody = buildRequestBody(systemMessage, userMessage, opts);
      requestBody.addProperty("stream", true);

      Duration requestTimeout = opts.timeoutSeconds() != null
          ? Duration.ofSeconds(opts.timeoutSeconds())
          : DEFAULT_TIMEOUT;

      HttpRequest request = HttpRequest.newBuilder()
          .uri(URI.create(endpoint))
          .header("Content-Type", "application/json")
          .header("Authorization", "Bearer " + apiKey)
          .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
          .timeout(requestTimeout)
          .build();

      HttpResponse<InputStream> response =
          httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
      LOG.info("LLM streaming response status: {}", response.statusCode());

      if (response.statusCode() != HttpStatus.OK) {
        String errBody = readAllAndClose(response.body());
        LOG.error("LLM streaming API error — status={}, body={}", response.statusCode(), errBody);
        throw new LLMException(
            "LLM API returned status " + response.statusCode() + ": " + errBody);
      }

      parseSseStream(response.body(), onDelta);
    } catch (LLMException e) {
      throw e;
    } catch (Exception e) {
      LOG.error("LLM streaming API call failed with exception", e);
      throw new LLMException("LLM API call failed", e);
    }
  }

  /**
   * Reads an OpenAI-style {@code text/event-stream} body and emits {@code delta.content}
   * fragments.
   */
  static void parseSseStream(InputStream in, Consumer<String> onDelta) throws IOException {
    try (BufferedReader reader =
        new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
      String line;
      while ((line = reader.readLine()) != null) {
        if (!line.startsWith("data: ")) {
          continue;
        }
        String payload = line.substring(SSE_DATA_PREFIX_LENGTH).trim();
        if ("[DONE]".equals(payload)) {
          break;
        }
        try {
          JsonObject json = JsonParser.parseString(payload).getAsJsonObject();
          JsonArray choices = json.getAsJsonArray("choices");
          if (choices == null || choices.isEmpty()) {
            continue;
          }
          JsonObject choice = choices.get(0).getAsJsonObject();
          JsonObject delta = choice.getAsJsonObject("delta");
          if (delta == null || !delta.has("content") || delta.get("content").isJsonNull()) {
            continue;
          }
          String content = delta.get("content").getAsString();
          if (!content.isEmpty() && onDelta != null) {
            onDelta.accept(content);
          }
        } catch (Exception e) {
          LOG.warn("Skipping malformed SSE data line: {}", line, e);
        }
      }
    }
  }

  private static String readAllAndClose(InputStream in) throws IOException {
    try (in) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private JsonObject buildRequestBody(
      String systemMessage, String userMessage, LLMOptions options) {
    JsonArray messages = new JsonArray();

    if (systemMessage != null && !systemMessage.isBlank()) {
      JsonObject sysMsg = new JsonObject();
      sysMsg.addProperty("role", "system");
      sysMsg.addProperty("content", systemMessage);
      messages.add(sysMsg);
    }

    JsonObject userMsg = new JsonObject();
    userMsg.addProperty("role", "user");
    userMsg.addProperty("content", userMessage);
    messages.add(userMsg);

    double temperature =
        options.temperature() != null ? options.temperature() : DEFAULT_TEMPERATURE;
    int maxTokens = options.maxTokens() != null ? options.maxTokens() : DEFAULT_MAX_TOKENS;

    JsonObject body = new JsonObject();
    body.addProperty("model", model);
    body.add("messages", messages);
    body.addProperty("temperature", temperature);
    body.addProperty("max_tokens", maxTokens);
    return body;
  }

  private String extractContent(String responseBody) throws LLMException {
    try {
      JsonObject json = JsonParser.parseString(responseBody).getAsJsonObject();
      return json
          .getAsJsonArray("choices")
          .get(0)
          .getAsJsonObject()
          .getAsJsonObject("message")
          .get("content")
          .getAsString()
          .trim();
    } catch (Exception e) {
      LOG.error("Failed to parse LLM response JSON: {}", responseBody, e);
      throw new LLMException("Failed to parse LLM response: " + responseBody, e);
    }
  }
}
