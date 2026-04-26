package oogasalad.view.authoring;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import oogasalad.model.authoring.Step;

/**
 * Named palette entries grouped by authoring category. Each entry builds a single top-level step
 * with conservative placeholder values designers can refine in the edit dialog.
 *
 * @author Andrew Li
 */
public final class StepPalette {

  /**
   * One menu row: a short label and a factory that returns a fresh step instance.
   *
   * @param label text shown on the palette button
   * @param factory creates the default step when chosen
   */
  public record Entry(String label, Supplier<Step> factory) {

    /**
     * Builds a new step from this entry.
     *
     * @return a new step instance
     */
    public Step create() {
      return factory.get();
    }
  }

  private StepPalette() {}

  /**
   * Ordered categories and their entries. Keys are section titles; values are palette rows in
   * display order.
   *
   * @return a new map each call so callers cannot corrupt shared state
   */
  public static LinkedHashMap<String, List<Entry>> categories() {
    LinkedHashMap<String, List<Entry>> map = new LinkedHashMap<>();

    map.put(
        "Cards",
        List.of(
            new Entry(
                "Deal cards",
                () ->
                    new Step.Action(
                        "deal",
                        linked(
                            "from", "drawPile",
                            "to", "hand",
                            "amount", 1,
                            "face", "up"))),
            new Entry(
                "Shuffle zone",
                () -> new Step.Action("shuffle", linked("zone", "drawPile"))),
            new Entry(
                "Flip top card",
                () ->
                    new Step.Action(
                        "flip", linked("zone", "drawPile", "index", -1))),
            new Entry(
                "Flip all cards face up",
                () -> new Step.Action("flipAll", linked("zone", "dealerHand"))),
            new Entry(
                "Move one card",
                () ->
                    new Step.Action(
                        "move",
                        linked("from", "drawPile", "to", "hand", "cardId", ""))),
            new Entry(
                "Draw random card",
                () ->
                    new Step.Action(
                        "drawRandom",
                        linked("from", "drawPile", "to", "hand", "face", "down"))),
            new Entry(
                "Move matching cards",
                () ->
                    new Step.Action(
                        "moveMatching",
                        linked(
                            "from",
                            "drawPile",
                            "to",
                            "discard",
                            "property",
                            "rank",
                            "value",
                            "A",
                            "face",
                            "up"))),
            new Entry(
                "Build deck into zone",
                () ->
                    new Step.Action(
                        "buildDeck",
                        linked("deck", "standard52", "zone", "drawPile")))));

    map.put(
        "Money",
        List.of(
            new Entry(
                "Place bet",
                () ->
                    new Step.Action(
                        "bet", linked("player", "player1", "amount", 10))),
            new Entry(
                "Double bet",
                () -> new Step.Action("doubleBet", linked("player", "player1"))),
            new Entry(
                "Payout",
                () ->
                    new Step.Action(
                        "payout",
                        linked("player", "player1", "multiplier", 1))),
            new Entry(
                "Add balance",
                () ->
                    new Step.Action(
                        "addBalance",
                        linked("player", "player1", "amount", 10))),
            new Entry(
                "Raise to amount",
                () ->
                    new Step.Action(
                        "raiseTo",
                        linked("player", "player1", "amount", 20)))));

    map.put(
        "Players and flow",
        List.of(
            new Entry(
                "Ask player choice",
                () ->
                    new Step.Action(
                        "askAction",
                        linked(
                            "player",
                            "player1",
                            "actions",
                            List.of("hit", "stand"),
                            "variable",
                            "playerAction"))),
            new Entry(
                "Jump to phase",
                () ->
                    new Step.Action("gotoPhase", linked("phase", "setup"))),
            new Entry(
                "Set player active",
                () ->
                    new Step.Action(
                        "setActive",
                        linked("player", "player1", "active", true)))));

    map.put(
        "Logic",
        List.of(
            new Entry(
                "If branch",
                () -> new Step.If("true", new ArrayList<>(), new ArrayList<>())),
            new Entry(
                "While loop",
                () -> new Step.While("false", new ArrayList<>())),
            new Entry(
                "For each",
                () ->
                    new Step.ForEach(
                        "players", "player", null, new ArrayList<>())),
            new Entry(
                "Call procedure",
                () -> new Step.Call("procedureName", linked()))));

    map.put(
        "Variables and scoring",
        List.of(
            new Entry(
                "Set variable",
                () ->
                    new Step.Action(
                        "setVar",
                        linked("variable", "myVar", "value", ""))),
            new Entry(
                "Calculate expression",
                () ->
                    new Step.Action(
                        "compute",
                        linked("variable", "result", "expression", "0"))),
            new Entry(
                "Evaluate hand",
                () ->
                    new Step.Action(
                        "evaluateHand",
                        linked("zone", "hand", "variable", "handTotal"))),
            new Entry(
                "Set round result",
                () ->
                    new Step.Action(
                        "setResult",
                        linked("player", "player1", "result", "PUSH"))),
            new Entry(
                "Change game parameter",
                () ->
                    new Step.Action(
                        "setParam",
                        linked("name", "bustThreshold", "value", 21)))));

    map.put(
        "Pools",
        List.of(
            new Entry(
                "Deposit to pool",
                () ->
                    new Step.Action(
                        "depositToPool",
                        linked("pool", "pot", "player", "player1", "amount", 10))),
            new Entry(
                "Award pool to player",
                () ->
                    new Step.Action(
                        "awardPool", linked("pool", "pot", "player", "player1"))),
            new Entry(
                "Reset pool",
                () -> new Step.Action("resetPool", linked("pool", "pot"))),
            new Entry(
                "Collect bets to pool",
                () -> new Step.Action("collectBetsToPool", linked("pool", "pot")))));

    map.put(
        "Setup and cleanup",
        List.of(
            new Entry(
                "Clear all zones",
                () -> new Step.Action("clearAllZones", linked())),
            new Entry(
                "Clear results",
                () -> new Step.Action("clearResults", linked()))));

    return map;
  }

  @SafeVarargs
  private static Map<String, Object> linked(Object... keysAndValues) {
    LinkedHashMap<String, Object> m = new LinkedHashMap<>();
    for (int i = 0; i + 1 < keysAndValues.length; i += 2) {
      m.put(String.valueOf(keysAndValues[i]), keysAndValues[i + 1]);
    }
    return m;
  }
}
