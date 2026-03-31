package oogasalad.model.config;

import java.util.List;
import java.util.Map;

/**
 * For deserialized card/deck JSON.
 *
 * @author Ashley Ruan
 */
public record CardConfig(String deckName, List<CardDefinition> cards) {

  public record CardDefinition(String id, String suit, String rank, Map<String, Object> attributes) {}
}
