package oogasalad.model.config.authoring;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Serializable authoring model for custom game compositions.
 *
 * @param gameId stable identifier
 * @param capabilities selected behaviors/modules
 * @param parameters optional per-capability tuning values
 * @author Allen Yao
 */
public record CustomGameDefinition(
    String gameId,
    Set<GameCapability> capabilities,
    Map<String, Object> parameters) {

  public CustomGameDefinition {
    Objects.requireNonNull(gameId, "gameId");
    Objects.requireNonNull(capabilities, "capabilities");
    Objects.requireNonNull(parameters, "parameters");
  }
}
