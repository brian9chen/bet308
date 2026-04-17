package oogasalad.model.sentence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.Step;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.util.ResourcePaths;
import org.junit.jupiter.api.Test;

class StepSentenceFormatterTest {

  private final StepSentenceFormatter formatter = new StepSentenceFormatter();

  @Test
  void actionDealUsesSchemaDescriptionAndParams() {
    Step.Action deal =
        new Step.Action(
            "deal",
            Map.of(
                "from", "drawPile",
                "to", "hand_p1",
                "amount", 2,
                "face", "up"));
    String line = formatter.formatStepSummary(deal);
    assertTrue(line.contains("Deal cards from one zone to another"), line);
    assertTrue(line.contains("drawPile"), line);
    assertTrue(line.contains("hand_p1"), line);
  }

  @Test
  void actionClearAllZonesNoParams() {
    Step.Action clear = new Step.Action("clearAllZones", Map.of());
    String line = formatter.formatStepSummary(clear);
    assertTrue(line.contains("Remove all cards from every zone"), line);
  }

  @Test
  void unknownActionFallsBackToGeneric() {
    Step.Action odd = new Step.Action("totallyUnknownAction", Map.of("x", 1));
    String line = formatter.formatStepSummary(odd);
    assertTrue(line.contains("totallyUnknownAction"), line);
    assertTrue(line.contains("x"), line);
  }

  @Test
  void ifBranchFormatting() {
    List<Step> steps =
        List.of(
            new Step.If(
                "player.score > 10",
                List.of(new Step.Action("setVar", Map.of("variable", "won", "value", true))),
                List.of(new Step.Action("setVar", Map.of("variable", "won", "value", false)))));
    List<String> lines = formatter.formatStepList(steps);
    assertTrue(lines.stream().anyMatch(s -> s.contains("If (player.score > 10)")));
    assertTrue(lines.stream().anyMatch(s -> s.contains("Then")));
    assertTrue(lines.stream().anyMatch(s -> s.contains("Else")));
    assertTrue(lines.stream().anyMatch(s -> s.contains("Set a game variable")));
  }

  @Test
  void forEachWithWhere() {
    Step.ForEach fe =
        new Step.ForEach(
            "players",
            "player",
            "player.role != 'Dealer'",
            List.of(new Step.Action("bet", Map.of("player", "p1", "amount", 5))));
    List<String> lines = formatter.formatStepList(List.of(fe));
    assertTrue(lines.get(0).contains("For each player in players"));
    assertTrue(lines.get(0).contains("where player.role != 'Dealer'"));
    assertTrue(lines.stream().anyMatch(s -> s.contains("bet")));
  }

  @Test
  void whileLoop() {
    Step.While w =
        new Step.While(
            "total < 21",
            List.of(new Step.Action("deal", Map.of("from", "a", "to", "b", "amount", 1))));
    List<String> lines = formatter.formatStepList(List.of(w));
    assertTrue(lines.get(0).contains("While (total < 21)"));
    assertTrue(lines.stream().anyMatch(s -> s.contains("Deal cards")));
  }

  @Test
  void callWithAndWithoutArgs() {
    Step.Call noArgs = new Step.Call("standardCleanup", Map.of());
    assertTrue(formatter.formatStepSummary(noArgs).contains("standardCleanup"));

    Step.Call withArgs = new Step.Call("myProc", Map.of("a", 1, "b", "x"));
    String s = formatter.formatStepSummary(withArgs);
    assertTrue(s.contains("myProc"));
    assertTrue(s.contains("a"));
  }

  @Test
  void nestedControlFlow() {
    Step innerIf =
        new Step.If(
            "x > 0",
            List.of(new Step.Action("flip", Map.of("zone", "z"))),
            List.of());
    Step.ForEach fe =
        new Step.ForEach("range(3)", "i", null, List.of(innerIf));
    List<String> lines = formatter.formatStepList(List.of(fe));
    assertTrue(lines.stream().anyMatch(l -> l.contains("For each i in range(3)")));
    assertTrue(lines.stream().anyMatch(l -> l.contains("If (x > 0)")));
    assertTrue(lines.stream().anyMatch(l -> l.contains("Flip a card")));
  }

  @Test
  void formatStepSummaryCoversAllStepKinds() {
    assertFalse(
        formatter.formatStepSummary(new Step.Action("shuffle", Map.of("zone", "d"))).isBlank());
    assertFalse(formatter.formatStepSummary(new Step.Call("p", Map.of())).isBlank());
    assertFalse(
        formatter
            .formatStepSummary(
                new Step.If("true", List.of(), List.of(new Step.Action("setVar", Map.of("variable", "a", "value", 1)))))
            .isBlank());
    assertFalse(
        formatter
            .formatStepSummary(new Step.ForEach("players", "p", null, List.of()))
            .isBlank());
    assertFalse(
        formatter
            .formatStepSummary(new Step.While("false", List.of()))
            .isBlank());
  }

  @Test
  void everySchemaActionProducesNonBlankSummary() {
    Map<String, StepSentenceFormatter.ActionSchemaEntry> schema =
        StepSentenceFormatter.loadDefaultActionSchema();
    assertFalse(schema.isEmpty(), "action_schema.json should load from test classpath");
    for (String actionName : schema.keySet()) {
      String summary =
          formatter.formatStepSummary(new Step.Action(actionName, Map.of()));
      assertFalse(summary == null || summary.isBlank(), "blank for action: " + actionName);
    }
  }

  @Test
  void blackjackDefinitionFormatsAllPhases() throws IOException {
    Path blackjack = ResourcePaths.resolveDataPrefixPath("data/games/default/blackjack.json");
    GameDefinition def = new GameDefinitionLoader().load(blackjack);
    var formatted = formatter.formatGame(def);
    assertEquals(def.phaseOrder().size(), formatted.phases().size());
    for (String phase : def.phaseOrder()) {
      List<String> lines = formatted.phases().get(phase);
      assertFalse(lines == null || lines.isEmpty(), "no lines for phase " + phase);
    }
    assertFalse(formatted.procedures().isEmpty());
    assertFalse(formatted.procedures().get("standardCleanup").isEmpty());
  }

  @Test
  void formatPhasesPreservesOrder() throws IOException {
    GameDefinition def =
        new GameDefinitionLoader()
            .load(ResourcePaths.resolveDataPrefixPath("data/games/default/blackjack.json"));
    var phases = formatter.formatPhases(def);
    int i = 0;
    for (String key : phases.keySet()) {
      assertEquals(def.phaseOrder().get(i++), key);
    }
  }

  @Test
  void formatHeaderIfUsesRawCondition() {
    Step.If s = new Step.If("hand.total > 21", List.of(), List.of());
    assertEquals("If hand.total > 21", formatter.formatHeader(s));
  }

  @Test
  void formatHeaderWhileUsesRawCondition() {
    Step.While w = new Step.While("count < 5", List.of());
    assertEquals("While count < 5", formatter.formatHeader(w));
  }

  @Test
  void formatHeaderForEachUsesVariableAndTarget() {
    Step.ForEach f = new Step.ForEach("players", "p", "p.active", List.of());
    String h = formatter.formatHeader(f);
    assertTrue(h.contains("For each p in players"), h);
    assertTrue(h.contains("where p.active"), h);
  }

  @Test
  void formatHeaderActionDelegatesToFormatStepSummary() {
    Step.Action a = new Step.Action("shuffle", Map.of("zone", "drawPile"));
    assertEquals(formatter.formatStepSummary(a), formatter.formatHeader(a));
  }

  @Test
  void formatHeaderCallDelegatesToFormatStepSummary() {
    Step.Call c = new Step.Call("foo", Map.of());
    assertEquals(formatter.formatStepSummary(c), formatter.formatHeader(c));
  }

  @Test
  void customSchemaEntryUsedWhenInjected() {
    var custom =
        new LinkedHashMap<String, StepSentenceFormatter.ActionSchemaEntry>();
    custom.put(
        "myAction",
        new StepSentenceFormatter.ActionSchemaEntry(
            "Do something special.", List.of("foo"), Map.of("foo", "the foo")));
    StepSentenceFormatter f = new StepSentenceFormatter(custom);
    String s = f.formatStepSummary(new Step.Action("myAction", Map.of("foo", 99)));
    assertTrue(s.contains("Do something special"), s);
    assertTrue(s.contains("99"), s);
  }
}
