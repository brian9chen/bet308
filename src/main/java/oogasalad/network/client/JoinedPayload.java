package oogasalad.network.client;

import java.util.List;

/**
 * @author Lydia Jung
 */
public record JoinedPayload(String playerId, String definitionJson, List<String> allHumanPlayerIds) {

  public JoinedPayload(String playerId, String definitionJson) {
    this(playerId, definitionJson, List.of(playerId));
  }
}
