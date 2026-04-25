package oogasalad.view.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javafx.scene.Scene;
import javafx.stage.Stage;
import oogasalad.model.authoring.CardEffect;
import oogasalad.model.authoring.CardEffect.EffectDescriptor;
import oogasalad.model.engine.effects.CardEffectRegistry;
import oogasalad.model.engine.effects.CardEffectTrigger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

/**
 * TestFX tests for the registry-driven {@link CardEffectsPanel}: verifies the panel reads its
 * effect catalog from {@link CardEffectRegistry}, defaults parameters from {@link
 * oogasalad.model.engine.effects.ParamSpec#defaultValue()}, and reports validation errors via
 * {@link CardEffectsPanel#validationErrors()}.
 *
 * <p>For headless CI, add this JVM arg:
 * {@code -Dtestfx.robot=glass -Dglass.platform=Monocle -Dmonocle.platform=Headless}
 */
@ExtendWith(ApplicationExtension.class)
class CardEffectsPanelTest {

  private CardEffectsPanel panel;

  @Start
  void start(Stage stage) {
    panel = new CardEffectsPanel(CardEffectRegistry.withBuiltins());
    stage.setScene(new Scene(panel, 800, 500));
    stage.show();
  }

  @Test
  void loadThenBuild_RegisteredSkipsAndDraws_producesEqualEffects(FxRobot robot) {
    Map<String, CardEffect> effects = new LinkedHashMap<>();
    effects.put("Skip",
        new CardEffect("onPlay", List.of(new EffectDescriptor("skipNext", Map.of()))));
    effects.put("DrawTwo",
        new CardEffect("onPlay", List.of(
            new EffectDescriptor("penaltyDraw", Map.of("amount", 2)))));

    robot.interact(() -> panel.load(effects));
    Map<String, CardEffect> rebuilt = panel.build();

    assertEquals(effects.keySet(), rebuilt.keySet());
    assertEquals("skipNext", rebuilt.get("Skip").effects().get(0).type());
    assertEquals(2, rebuilt.get("DrawTwo").effects().get(0).intParam("amount", -1));
  }

  @Test
  void validationOnLoad_CleanOnPlayEffect_hasNoErrors(FxRobot robot) {
    Map<String, CardEffect> effects = Map.of(
        "Skip", new CardEffect("onPlay", List.of(new EffectDescriptor("skipNext", Map.of()))));
    robot.interact(() -> panel.load(effects));
    assertTrue(panel.validationErrors().isEmpty(),
        "well-formed onPlay/skipNext should produce no errors, got "
            + panel.validationErrors());
  }

  @Test
  void validationOnLoad_UnknownEffectType_reportsMentioningTypeName(FxRobot robot) {
    Map<String, CardEffect> effects = Map.of(
        "Bogus", new CardEffect("onPlay", List.of(new EffectDescriptor("noSuchEffect", Map.of()))));
    robot.interact(() -> panel.load(effects));
    List<String> errs = panel.validationErrors();
    assertFalse(errs.isEmpty(), "unknown effect type should be reported");
    assertTrue(errs.stream().anyMatch(s -> s.contains("noSuchEffect")),
        "expected error mentioning 'noSuchEffect', got " + errs);
  }

  @Test
  void validationOnLoad_MissingAddScoreParam_reportsAmount(FxRobot robot) {
    Map<String, CardEffect> effects = Map.of(
        "Score", new CardEffect("onPlay", List.of(new EffectDescriptor("addScore", Map.of()))));
    robot.interact(() -> panel.load(effects));
    List<String> errs = panel.validationErrors();
    assertTrue(errs.stream().anyMatch(s -> s.contains("amount")),
        "expected missing 'amount' error, got " + errs);
  }

  @Test
  void validationOnLoad_OnDiscardWithSkipNext_reportsTriggerCompatibility(FxRobot robot) {
    Map<String, CardEffect> effects = Map.of(
        "Skip", new CardEffect(CardEffectTrigger.ON_DISCARD.jsonName(),
            List.of(new EffectDescriptor("skipNext", Map.of()))));
    robot.interact(() -> panel.load(effects));
    List<String> errs = panel.validationErrors();
    assertTrue(errs.stream().anyMatch(s -> s.contains("does not support trigger")),
        "expected trigger compatibility error, got " + errs);
  }

  @Test
  void validationOnLoad_UnknownTriggerName_reportsTriggerKey(FxRobot robot) {
    Map<String, CardEffect> effects = Map.of(
        "Skip", new CardEffect("onAfterParty",
            List.of(new EffectDescriptor("skipNext", Map.of()))));
    robot.interact(() -> panel.load(effects));
    List<String> errs = panel.validationErrors();
    assertTrue(errs.stream().anyMatch(s -> s.contains("onAfterParty")),
        "expected unknown trigger 'onAfterParty' to be reported, got " + errs);
  }

  @Test
  void defaultConstructor_BuiltinsRegistry_createsUsablePanel() {
    CardEffectsPanel p = new CardEffectsPanel();
    assertNotNull(p, "default ctor must produce a panel using builtin registry");
  }

  @Test
  void merge_IncomingRanks_mergesNewAndOverwritesSkip(FxRobot robot) {
    Map<String, CardEffect> initial = Map.of(
        "Skip", new CardEffect("onPlay", List.of(new EffectDescriptor("skipNext", Map.of()))));
    robot.interact(() -> panel.load(initial));

    Map<String, CardEffect> incoming = Map.of(
        "Reverse", new CardEffect("onPlay",
            List.of(new EffectDescriptor("reverseDirection", Map.of()))),
        "Skip", new CardEffect("onPlay", List.of(
            new EffectDescriptor("skipNext", Map.of("variable", "skipFlag")))));

    robot.interact(() -> panel.merge(incoming));

    Map<String, CardEffect> result = panel.build();
    assertTrue(result.containsKey("Skip"));
    assertTrue(result.containsKey("Reverse"));
    assertEquals("skipFlag",
        result.get("Skip").effects().get(0).params().get("variable"),
        "merge should overwrite existing rank entries");
  }
}
