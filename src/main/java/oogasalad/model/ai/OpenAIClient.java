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

/**
 * {@link LLMClient} implementation backed by the OpenAI Chat Completions API.
 * Uses {@code java.net.http.HttpClient} — no extra dependencies needed.
 *
 * @author Brian Chen
 */
public class OpenAIClient implements LLMClient {

  private static final String DEFAULT_ENDPOINT = "https://api.openai.com/v1/chat/completions";
  private static final String DEFAULT_MODEL = "gpt-4o-mini";
  private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

  private final String apiKey;
  private final String model;
  private final String endpoint;
  private final HttpClient httpClient;

  /**
   * @param apiKey OpenAI API key (must not be null or blank)
   */
  public OpenAIClient(String apiKey) {
    this(apiKey, DEFAULT_MODEL, DEFAULT_ENDPOINT);
  }

  /**
   * @param apiKey   OpenAI API key
   * @param model    model identifier (e.g. "gpt-4o-mini", "gpt-4o")
   * @param endpoint full URL for the chat completions endpoint
   */
  public OpenAIClient(String apiKey, String model, String endpoint) {
    this.apiKey = Objects.requireNonNull(apiKey, "apiKey");
    this.model = Objects.requireNonNull(model, "model");
    this.endpoint = Objects.requireNonNull(endpoint, "endpoint");
    this.httpClient = HttpClient.newBuilder().connectTimeout(DEFAULT_TIMEOUT).build();
  }

  @Override
  public String complete(String prompt) throws LLMException {
    Objects.requireNonNull(prompt, "prompt");
    try {
      JsonObject requestBody = buildRequestBody(prompt);
      HttpRequest request = HttpRequest.newBuilder()
          .uri(URI.create(endpoint))
          .header("Content-Type", "application/json")
          .header("Authorization", "Bearer " + apiKey)
          .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString()))
          .timeout(DEFAULT_TIMEOUT)
          .build();

      HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() != 200) {
        throw new LLMException(
            "OpenAI API returned status " + response.statusCode() + ": " + response.body());
      }
      return extractContent(response.body());
    } catch (LLMException e) {
      throw e;
    } catch (Exception e) {
      throw new LLMException("OpenAI API call failed", e);
    }
  }

  private JsonObject buildRequestBody(String prompt) {
    JsonObject userMessage = new JsonObject();
    userMessage.addProperty("role", "user");
    userMessage.addProperty("content", prompt);

    JsonArray messages = new JsonArray();
    messages.add(userMessage);

    JsonObject body = new JsonObject();
    body.addProperty("model", model);
    body.add("messages", messages);
    body.addProperty("temperature", 0.7);
    body.addProperty("max_tokens", 50);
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
      throw new LLMException("Failed to parse OpenAI response: " + responseBody, e);
    }
  }
}
