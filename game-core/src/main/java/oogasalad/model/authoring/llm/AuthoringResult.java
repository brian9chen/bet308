package oogasalad.model.authoring.llm;

import java.nio.file.Path;
import java.util.List;
import oogasalad.model.authoring.GameDefinition;

/**
 * Outcome of a successful LLM authoring generation. {@code savedPath} is where the draft JSON
 * was written so callers can route the editor to it. {@code validationIssues} lists any
 * non-error warnings from the final validator pass; it is empty or warnings-only on success.
 *
 * @author Michael Lei
 */
public record AuthoringResult(
    GameDefinition definition, Path savedPath, List<String> validationIssues) {}
