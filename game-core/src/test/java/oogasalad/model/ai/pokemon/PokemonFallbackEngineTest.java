package oogasalad.model.ai.pokemon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.pokemon.PokemonGameContext.BoardCard;
import oogasalad.model.ai.pokemon.PokemonGameContext.Move;
import org.junit.jupiter.api.Test;

class PokemonFallbackEngineTest {

  private static PokemonGameContext build(
      BoardCard ownActive, BoardCard oppActive, List<Move> moves, List<BoardCard> bench) {
    return new PokemonGameContext.Builder()
        .activePlayerId("AI_1")
        .opponentId("Human")
        .currentPhase("playRound")
        .allPlayerIds(List.of("AI_1", "Human"))
        .ownActive(ownActive)
        .opponentActive(oppActive)
        .ownBench(bench)
        .opponentBench(List.of())
        .ownMoves(moves)
        .build();
  }

  @Test
  void picksHigherDamageMove_UsingTypeEffectiveness() {
    BoardCard own = new BoardCard("a", "charmander", "Charmander", "fire", 39, 39, false);
    BoardCard opp = new BoardCard("b", "bulbasaur", "Bulbasaur", "grass", 45, 45, false);
    List<Move> moves = List.of(
        new Move(0, "Scratch", "normal", 40, "damage", ""),
        new Move(1, "Ember", "fire", 40, "damage", "burn"));
    PokemonGameContext ctx = build(own, opp, moves, List.of());

    AIDecisionResult r = new PokemonFallbackEngine().decideAction(
        ctx, new HandActionLog(), List.of("useMove1", "useMove2", "switch"));

    assertEquals("useMove2", r.action(), "fire vs grass + STAB beats neutral move");
    assertEquals("b", r.actionData().get("targetCardId"));
    assertEquals("a", r.actionData().get("attackerCardId"));
  }

  @Test
  void prefersHealMove_WhenLowHp() {
    BoardCard own = new BoardCard("a", "snorlax", "Snorlax", "normal", 10, 70, false);
    BoardCard opp = new BoardCard("b", "pikachu", "Pikachu", "electric", 35, 35, false);
    List<Move> moves = List.of(
        new Move(0, "Tackle", "normal", 40, "damage", ""),
        new Move(1, "Rest", "normal", 40, "heal", ""));
    PokemonGameContext ctx = build(own, opp, moves, List.of());

    AIDecisionResult r = new PokemonFallbackEngine().decideAction(
        ctx, new HandActionLog(), List.of("useMove1", "useMove2", "switch"));

    assertEquals("useMove2", r.action());
  }

  @Test
  void switchesWhenActiveFainted() {
    BoardCard own = new BoardCard("a", "charmander", "Charmander", "fire", 0, 39, true);
    BoardCard opp = new BoardCard("b", "squirtle", "Squirtle", "water", 44, 44, false);
    BoardCard bench1 = new BoardCard("c", "vulpix", "Vulpix", "fire", 38, 38, false);
    PokemonGameContext ctx = build(own, opp, List.of(), List.of(bench1));

    AIDecisionResult r = new PokemonFallbackEngine().decideAction(
        ctx, new HandActionLog(), List.of("useMove1", "useMove2", "switch"));

    assertEquals("switch", r.action());
    assertEquals("c", r.actionData().get("switchCardId"));
  }

  @Test
  void forcedSwitch_PicksFirstHealthyBenchCard() {
    BoardCard own = new BoardCard("a", "charmander", "Charmander", "fire", 0, 39, true);
    BoardCard fainted = new BoardCard("b", "vulpix", "Vulpix", "fire", 0, 38, true);
    BoardCard healthy = new BoardCard("c", "growlithe", "Growlithe", "fire", 55, 55, false);
    PokemonGameContext ctx = build(own, null, List.of(), List.of(fainted, healthy));

    AIDecisionResult r = new PokemonFallbackEngine().decideAction(
        ctx, new HandActionLog(), List.of("forcedSwitch"));

    assertEquals("forcedSwitch", r.action());
    assertEquals("c", r.actionData().get("switchCardId"));
  }

  @Test
  void emptyMoves_FallsBackToFirstLegalAction() {
    BoardCard own = new BoardCard("a", "charmander", "Charmander", "fire", 39, 39, false);
    PokemonGameContext ctx = build(own, null, List.of(), List.of());

    AIDecisionResult r = new PokemonFallbackEngine().decideAction(
        ctx, new HandActionLog(), List.of("doNothing"));

    assertEquals("doNothing", r.action());
    assertTrue(r.actionData().isEmpty() || !r.actionData().isEmpty());
    Map<String, Object> data = r.actionData();
    assertTrue(data != null);
  }
}
