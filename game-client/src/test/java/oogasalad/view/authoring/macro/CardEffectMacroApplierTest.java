package oogasalad.view.authoring.macro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javafx.scene.Scene;
import javafx.stage.Stage;
import oogasalad.model.authoring.CardEffect;
import oogasalad.model.authoring.CardEffect.EffectDescriptor;
import oogasalad.model.engine.effects.CardEffectRegistry;
import oogasalad.view.authoring.CardEffectsPanel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

/**
 * Unit tests for {@link CardEffectMacroApplier}: verifies inline params, nested {@code params}
 * objects, multi-rank merges, and rejection of malformed payloads.
 *
 * <p>Each macro file under {@code resources/macros/cardEffects/} is also smoke-tested by parsing
 * via this applier — keeps the index entries in lock-step with their JSON payloads.
 *
 * <p>For headless CI, add this JVM arg:
 * {@code -Dtestfx.robot=glass -Dglass.platform=Monocle -Dmonocle.platform=Headless}
 */
@ExtendWith(ApplicationExtension.class)
class CardEffectMacroApplierTest {

  private CardEffectsPanel panel;

  @Start
  void start(Stage stage) {
    panel = new CardEffectsPanel(CardEffectRegistry.withBuiltins());
    stage.setScene(new Scene(panel, 600, 400));
    stage.show();
  }

  @Test
  void apply_InlineJsonPenaltyDraw_parsesAmountOnPanel(FxRobot robot) throws IOException {
    String json = """
        {
          "cardEffects": {
            "DrawTwo": {
              "trigger": "onPlay",
              "effects": [
                { "type": "penaltyDraw", "amount": 2 }
              ]
            }
          }
        }
        """;
    robot.interact(() -> applyJson(json));
    Map<String, CardEffect> built = panel.build();
    EffectDescriptor d = built.get("DrawTwo").effects().get(0);
    assertEquals("penaltyDraw", d.type());
    assertEquals(2, d.intParam("amount", -1));
  }

  @Test
  void apply_NestedParamsObject_addScoreReadsAmount(FxRobot robot) throws IOException {
    String json = """
        {
          "cardEffects": {
            "Score": {
              "trigger": "onPlay",
              "effects": [
                { "type": "addScore", "params": { "amount": 5 } }
              ]
            }
          }
        }
        """;
    robot.interact(() -> applyJson(json));
    EffectDescriptor d = panel.build().get("Score").effects().get(0);
    assertEquals(5, d.intParam("amount", -1));
  }

  @Test
  void apply_AfterSeededLoad_mergesAdditionalRanks(FxRobot robot) throws IOException {
    Map<String, CardEffect> seed = new LinkedHashMap<>();
    seed.put("Skip",
        new CardEffect("onPlay", List.of(new EffectDescriptor("skipNext", Map.of()))));
    robot.interact(() -> panel.load(seed));

    String bundle = """
        {
          "cardEffects": {
            "Reverse": {
              "trigger": "onPlay",
              "effects": [{ "type": "reverseDirection" }]
            },
            "Wild": {
              "trigger": "onPlay",
              "effects": [{ "type": "chooseColor" }]
            }
          }
        }
        """;
    robot.interact(() -> applyJson(bundle));
    Map<String, CardEffect> built = panel.build();
    assertTrue(built.containsKey("Skip"), "pre-existing rank preserved");
    assertTrue(built.containsKey("Reverse"));
    assertTrue(built.containsKey("Wild"));
  }

  @Test
  void apply_JsonWithoutCardEffectsKey_throwsIOException() {
    String json = "{ \"foo\": {} }";
    assertThrows(IOException.class,
        () -> CardEffectMacroApplier.apply(stream(json), panel));
  }

  @Test
  void apply_nullJsonStream_throwsNullPointer() {
    assertThrows(NullPointerException.class, () -> CardEffectMacroApplier.apply(null, panel));
  }

  @Test
  void apply_nullPanel_throwsNullPointer() {
    assertThrows(
        NullPointerException.class,
        () -> CardEffectMacroApplier.apply(stream("{ \"cardEffects\": {} }"), null));
  }

  @Test
  void apply_skipNextInline_mergesIntoPanel(FxRobot robot) throws IOException {
    String json =
        """
        {
          "cardEffects": {
            "skipFx": {
              "trigger": "onPlay",
              "effects": [ { "type": "skipNext", "amount": 1 } ]
            }
          }
        }
        """;
    robot.interact(() -> applyJson(json));
    Map<String, CardEffect> built = panel.build();
    assertTrue(built.containsKey("skipFx"));
    CardEffect ce = built.get("skipFx");
    assertEquals("onPlay", ce.trigger());
    assertEquals(1, ce.effects().size());
    assertEquals("skipNext", ce.effects().getFirst().type());
    Object amount = ce.effects().getFirst().params().get("amount");
    assertEquals(1, ((Number) amount).intValue());
  }

  @Test
  void allBundledMacroJsonResources_applyWithoutValidationErrors(FxRobot robot) {
    String[] files = {
        "uno_skip.json",
        "uno_reverse.json",
        "uno_draw_two.json",
        "uno_wild.json",
        "uno_wild_draw_four.json",
        "uno_action_card_bundle.json",
        "extra_turn_on_ace.json",
        "swap_hands_on_jack.json"
    };
    for (String file : files) {
      String path = "/macros/cardEffects/" + file;
      try (InputStream in = CardEffectMacroApplierTest.class.getResourceAsStream(path)) {
        assertNotNull(in, "missing classpath resource: " + path);
        robot.interact(() -> {
          try {
            CardEffectMacroApplier.apply(in, panel);
          } catch (IOException e) {
            throw new RuntimeException("failed to apply " + path, e);
          }
        });
      } catch (IOException e) {
        throw new RuntimeException(e);
      }
    }
    assertTrue(panel.validationErrors().isEmpty(),
        "all bundled macros should validate cleanly: " + panel.validationErrors());
  }

  private void applyJson(String json) {
    try {
      CardEffectMacroApplier.apply(stream(json), panel);
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  private static InputStream stream(String json) {
    return new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
  }
}
