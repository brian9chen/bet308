package oogasalad.model.authoring;

import java.util.List;

/**
 * A reusable procedure (macro) that can be called from phase steps. Reduces duplication for common
 * patterns like "deal to all players" or "standard cleanup".
 *
 * @param params parameter names that must be provided when calling the procedure
 * @param steps the steps to execute, with parameter references resolved at call time
 * @author Michael Lei
 */
public record Procedure(
    List<String> params,
    List<Step> steps
) {}
