package oogasalad.model.authoring.llm;

import java.util.Objects;

/**
 * User input for an LLM-assisted authoring generation. Either a from-scratch request (free-form
 * user prompt, no base game) or a variation (prompt + raw JSON of an existing working game).
 *
 * <p>The raw JSON (not a parsed {@code GameDefinition}) is intentional — the LLM benefits from
 * seeing the exact field order and formatting conventions of real files, which round-tripping
 * through the loader would erase.
 *
 * @author Michael Lei
 */
public record AuthoringRequest(String userPrompt, String baseGameJson) {

  public AuthoringRequest {
    Objects.requireNonNull(userPrompt, "userPrompt");
    if (userPrompt.isBlank()) {
      throw new IllegalArgumentException("userPrompt must not be blank");
    }
  }

  public static AuthoringRequest fromScratch(String userPrompt) {
    return new AuthoringRequest(userPrompt, null);
  }

  public static AuthoringRequest variation(String userPrompt, String baseGameJson) {
    return new AuthoringRequest(userPrompt, Objects.requireNonNull(baseGameJson, "baseGameJson"));
  }

  public boolean hasBaseGame() {
    return baseGameJson != null && !baseGameJson.isBlank();
  }
}
