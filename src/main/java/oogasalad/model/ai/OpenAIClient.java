package oogasalad.model.ai;

import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Objects;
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
        endpoint, model, apiKey.substring(0, Math.min(8, apiKey.length())));
  }

  @Override
  public String complete(String prompt) throws LLMException {
    return complete(null, prompt);
  }

  @Override
  public String complete(String systemMessage, String userMessage) throws LLMException {
    Objects.requireNonNull(userMessage, "userMessage");
    try {
      JsonObject requestBody = buildRequestBody(systemMessage, userMessage);
      LOG.info("Sending LLM request to {} with model={}", endpoint, model);
      LOG.info("Request body:\n{}", requestBody);

      HttpRequest request = HttpRequest.newBuilder()
          .uri(URI.create(endpoint))
          .header("Content-Type", "application/json")
          .header("Authorization", "Bearer " + apiKey)
          .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
          .timeout(DEFAULT_TIMEOUT)
          .build();

      HttpResponse<String> response =
          httpClient.send(request, HttpResponse.BodyHandlers.ofString());
      LOG.info("LLM response status: {}", response.statusCode());

      if (response.statusCode() != 200) {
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

  private JsonObject buildRequestBody(String systemMessage, String userMessage) {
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

    JsonObject body = new JsonObject();
    body.addProperty("model", model);
    body.add("messages", messages);
    body.addProperty("temperature", 0.4);
    body.addProperty("max_tokens", 5000);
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
