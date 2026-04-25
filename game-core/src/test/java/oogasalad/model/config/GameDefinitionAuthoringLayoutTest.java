package oogasalad.model.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.authoring.Phase;
import org.junit.jupiter.api.Test;

/**
 * {@link GameDefinition#authoringZoneLayout()} persistence via {@link GameDefinitionLoader} and
 * {@link GameDefinitionWriter}.
 */
class GameDefinitionAuthoringLayoutTest {

  private final GameDefinitionLoader loader = new GameDefinitionLoader();
  private final GameDefinitionWriter writer = new GameDefinitionWriter();

  @Test
  void loadFromString_JsonWithAuthoringZoneLayout_ParsesCoordinates() {
    String json =
        """
        {
          "meta": {
            "name": "LayoutTest",
            "description": "",
            "minPlayers": 1,
            "maxPlayers": 4,
            "category": "test"
          },
          "phaseOrder": ["main"],
          "phases": {
            "main": { "steps": [] }
          },
          "authoringZoneLayout": {
            "drawPile": [0.1, 0.25],
            "hand": [0.5, 0.75]
          }
        }
        """;

    GameDefinition def = loader.loadFromString(json);

    Map<String, List<Double>> layout = def.authoringZoneLayout();
    assertEquals(2, layout.size());
    assertEquals(0.1, layout.get("drawPile").get(0), 1e-12);
    assertEquals(0.25, layout.get("drawPile").get(1), 1e-12);
    assertEquals(0.5, layout.get("hand").get(0), 1e-12);
    assertEquals(0.75, layout.get("hand").get(1), 1e-12);
  }

  @Test
  void loadFromString_NoAuthoringLayoutField_ResultsInEmptyMap() {
    String json =
        """
        {
          "meta": {
            "name": "X",
            "description": "",
            "minPlayers": 1,
            "maxPlayers": 2,
            "category": "test"
          },
          "phaseOrder": ["main"],
          "phases": { "main": { "steps": [] } }
        }
        """;

    GameDefinition def = loader.loadFromString(json);
    assertTrue(def.authoringZoneLayout().isEmpty());
  }

  @Test
  void toJsonAndLoad_PresetAuthoringLayout_AfterRoundTripMatches() {
    GameDefinition original =
        new GameDefinition(
            Map.of(),
            Map.of(),
            Map.of(),
            Map.of(),
            null,
            Map.of(),
            List.of("main"),
            Map.of("main", new Phase(List.of())),
            Map.of(),
            null,
            null,
            Map.of(),
            new GameMeta("RoundTrip", "", 1, 4, "test", null),
            Map.of(),
            null,
            Map.of(),
            Map.of(
                "zoneA", List.of(0.0, 1.0),
                "zoneB", List.of(0.33, 0.66)));

    String json = writer.toJson(original);
    GameDefinition roundTripped = loader.loadFromString(json);

    Map<String, List<Double>> a = original.authoringZoneLayout();
    Map<String, List<Double>> b = roundTripped.authoringZoneLayout();
    assertEquals(a.size(), b.size());
    for (String key : a.keySet()) {
      assertEquals(a.get(key).get(0), b.get(key).get(0), 1e-12);
      assertEquals(a.get(key).get(1), b.get(key).get(1), 1e-12);
    }
  }
}
