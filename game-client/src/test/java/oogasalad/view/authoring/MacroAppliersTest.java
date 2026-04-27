package oogasalad.view.authoring;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import oogasalad.view.authoring.DeckMacroLoadTarget;
import oogasalad.view.authoring.ParamPanel;
import oogasalad.view.authoring.PoolPanel;
import oogasalad.view.authoring.TableCanvasPanel;
import oogasalad.view.authoring.macro.DeckMacroApplier;
import oogasalad.view.authoring.macro.ParamMacroApplier;
import oogasalad.view.authoring.macro.PoolMacroApplier;
import oogasalad.view.authoring.macro.ZoneMacroApplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Covers DeckMacroApplier, ParamMacroApplier, PoolMacroApplier, and ZoneMacroApplier by verifying
 * they parse JSON and delegate to deck targets or panels (mocked here).
 *
 * <p>Card-effect macro parsing with a real {@link CardEffectsPanel} lives in
 * {@link CardEffectMacroApplierTest} (JavaFX + TestFX); Mockito cannot reliably mock JavaFX
 * {@code Node} subclasses such as {@code CardEffectsPanel}, which would break this entire class.
 */
@ExtendWith(MockitoExtension.class)
class MacroAppliersTest {

  @Mock private DeckMacroLoadTarget deckTarget;
  @Mock private TableCanvasPanel zoneTarget;
  @Mock private ParamPanel paramPanel;
  @Mock private PoolPanel poolPanel;

  @Test
  void deckMacroApplier_apply_callsLoadDecks() throws IOException {
    String json =
        """
        {
          "deckSource": "data/cards/test.json",
          "rankValues": { "A": [1, 11] },
          "decks": {
            "main": {
              "id": "main",
              "cards": [ { "cardTypeId": "c1", "count": 2 } ],
              "shuffle": { "strategy": "random" },
              "draw": { "from": "top" },
              "reshuffle": { "whenEmpty": false }
            }
          }
        }
        """;
    try (InputStream in = stream(json)) {
      DeckMacroApplier.apply(in, deckTarget);
    }
    verify(deckTarget)
        .loadDecks(
            argThat(
                m ->
                    m.size() == 1
                        && m.containsKey("main")
                        && m.get("main").id().equals("main")
                        && m.get("main").cards().getFirst().cardTypeId().equals("c1")),
            eq("data/cards/test.json"),
            eq(Map.of("A", List.of(1, 11))));
  }

  @Test
  void deckMacroApplier_missingDeckSource_throwsIOException() {
    String json = "{ \"decks\": {} }";
    IOException ex =
        assertThrows(IOException.class, () -> DeckMacroApplier.apply(stream(json), deckTarget));
    assertTrue(ex.getMessage().contains("deckSource"));
  }

  @Test
  void deckMacroApplier_nullStream_throws() {
    assertThrows(NullPointerException.class, () -> DeckMacroApplier.apply(null, deckTarget));
  }

  @Test
  void paramMacroApplier_apply_callsLoad() throws IOException {
    String json =
        """
        {
          "params": {
            "ante": { "type": "number", "default": 5 },
            "flag": { "type": "boolean", "default": true },
            "label": { "type": "string", "default": "x" }
          }
        }
        """;
    try (InputStream in = stream(json)) {
      ParamMacroApplier.apply(in, paramPanel);
    }
    verify(paramPanel).load(anyMap());
  }

  @Test
  void paramMacroApplier_missingParams_throws() {
    String json = "{ \"other\": {} }";
    assertThrows(IOException.class, () -> ParamMacroApplier.apply(stream(json), paramPanel));
  }

  @Test
  void poolMacroApplier_apply_callsLoad() throws IOException {
    String json =
        """
        {
          "pools": {
            "pot": { "initialValue": 100 },
            "side": { "initialValue": 0 }
          }
        }
        """;
    try (InputStream in = stream(json)) {
      PoolMacroApplier.apply(in, poolPanel);
    }
    verify(poolPanel).load(anyMap());
  }

  @Test
  void poolMacroApplier_missingPools_throws() {
    String json = "{ \"params\": {} }";
    assertThrows(IOException.class, () -> PoolMacroApplier.apply(stream(json), poolPanel));
  }

  @Test
  void zoneMacroApplier_apply_callsLoadZones() throws IOException {
    String json =
        """
        {
          "zones": {
            "hand": {
              "id": "hand",
              "owner": "p1",
              "visibility": { "default": "faceUp" },
              "ordering": "list",
              "perPlayer": true,
              "effectRole": "NONE"
            }
          }
        }
        """;
    try (InputStream in = stream(json)) {
      ZoneMacroApplier.apply(in, zoneTarget);
    }
    verify(zoneTarget).loadZones(anyMap());
  }

  @Test
  void zoneMacroApplier_missingZones_throws() {
    String json = "{ \"pools\": {} }";
    assertThrows(IOException.class, () -> ZoneMacroApplier.apply(stream(json), zoneTarget));
  }

  @Test
  void paramMacroApplier_nullStream_throws() {
    assertThrows(NullPointerException.class, () -> ParamMacroApplier.apply(null, paramPanel));
  }

  @Test
  void poolMacroApplier_nullStream_throws() {
    assertThrows(NullPointerException.class, () -> PoolMacroApplier.apply(null, poolPanel));
  }

  @Test
  void zoneMacroApplier_nullStream_throws() {
    assertThrows(NullPointerException.class, () -> ZoneMacroApplier.apply(null, zoneTarget));
  }

  private static ByteArrayInputStream stream(String s) {
    return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));
  }
}
