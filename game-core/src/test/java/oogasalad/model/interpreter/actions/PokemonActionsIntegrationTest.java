package oogasalad.model.interpreter.actions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.Step;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.interpreter.ActionExecutor;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.battle.BattleCardState;
import oogasalad.model.runtime.battle.StatusEffect;
import org.junit.jupiter.api.Test;

/**
 * Integration tests that exercise the new Pokémon action handlers through the standard
 * {@link ActionExecutor} dispatch pipeline. Validates that the JSON-level action ids are correctly
 * registered and that the side-table {@code BattleRoster} is mutated as expected.
 *
 * @author Michael Lei
 */
class PokemonActionsIntegrationTest {

  private static final long FIXED_SEED = 1234L;

  private ActionExecutor executor;
  private GameState state;

  private void setup() {
    Map<String, CardTemplate> cardTypes = new LinkedHashMap<>();
    cardTypes.put("charmander", new CardTemplate(
        "charmander", "Charmander", "fire", "charmander", "fire",
        List.of(39),
        List.of("fire", "move:Scratch:normal:40:damage::", "move:Ember:fire:40:damage:burn:0.2"),
        "", ""));
    cardTypes.put("bulbasaur", new CardTemplate(
        "bulbasaur", "Bulbasaur", "grass", "bulbasaur", "grass",
        List.of(45),
        List.of("grass", "move:Tackle:normal:35:damage::", "move:VineWhip:grass:45:damage::"),
        "", ""));

    Map<String, ZoneDefinition> zones = new LinkedHashMap<>();
    zones.put("active", new ZoneDefinition("active", null, Map.of(), "list", true));
    zones.put("bench", new ZoneDefinition("bench", null, Map.of(), "list", true));

    GameDefinition def = new GameDefinition(
        cardTypes,
        Map.of(),
        zones,
        Map.of(),
        new PlayerDefinition(null, "Player", "human", 0),
        Map.of(),
        List.of(),
        Map.of());
    state = new GameState(def, List.of("p1", "p2"), new Random(FIXED_SEED));
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);
    executor = new ActionExecutor(state, evaluator);
  }

  private CardInstance addCard(String zoneId, String cardTypeId) {
    CardInstance ci = state.createCardInstance(cardTypeId, true);
    state.zone(zoneId).addToTop(ci);
    return ci;
  }

  private void run(String action, Map<String, Object> params) {
    executor.execute(new Step.Action(action, params));
  }

  @Test
  void initBattleZone_RegistersAllCardsWithMaxHpFromTemplate() {
    setup();
    addCard("active_p1", "charmander");
    addCard("bench_p1", "bulbasaur");

    run("initBattleZone", Map.of("zone", "active_p1"));
    run("initBattleZone", Map.of("zone", "bench_p1"));

    assertEquals(2, state.battleRoster().size());
    BattleCardState charmander = state.battleRoster().get("card_0");
    BattleCardState bulbasaur = state.battleRoster().get("card_1");
    assertNotNull(charmander);
    assertNotNull(bulbasaur);
    assertEquals(39, charmander.maxHp());
    assertEquals(45, bulbasaur.maxHp());
  }

  @Test
  void damageCard_AppliesTypeMultiplierAndStab() {
    setup();
    CardInstance attacker = addCard("active_p1", "charmander");
    CardInstance defender = addCard("active_p2", "bulbasaur");
    run("initBattleCard", Map.of("cardId", attacker.instanceId()));
    run("initBattleCard", Map.of("cardId", defender.instanceId()));

    run("damageCard", Map.of(
        "targetCardId", defender.instanceId(),
        "attackerCardId", attacker.instanceId(),
        "moveType", "fire",
        "power", 40,
        "dealtVar", "lastDamage",
        "effectivenessVar", "lastMul"));

    BattleCardState d = state.battleRoster().get(defender.instanceId());
    assertTrue(d.currentHp() < 45, "expected damage to reduce HP");
    assertEquals(2.0, ((Number) state.getVariable("lastMul")).doubleValue(), 1e-9);
    int damage = ((Number) state.getVariable("lastDamage")).intValue();
    // No damage scale: 40 power * 2.0 type * 1.5 STAB = 120 damage. The defender's full HP is
    // tested with a low value (45 from the in-test template) so damage clamps at 45.
    assertEquals(45, damage, "fire vs grass + STAB should clamp at the defender's HP");
  }

  @Test
  void healCard_RestoresHpUpToMax() {
    setup();
    CardInstance c = addCard("active_p1", "charmander");
    run("initBattleCard", Map.of("cardId", c.instanceId()));
    state.battleRoster().get(c.instanceId()).damage(20);

    run("healCard", Map.of("targetCardId", c.instanceId(), "amount", 100));

    assertEquals(39, state.battleRoster().get(c.instanceId()).currentHp());
  }

  @Test
  void applyStatus_AddsStatusToTarget() {
    setup();
    CardInstance c = addCard("active_p1", "charmander");
    run("initBattleCard", Map.of("cardId", c.instanceId()));

    run("applyStatus", Map.of("targetCardId", c.instanceId(), "status", "poison", "chance", 1.0));

    assertTrue(state.battleRoster().get(c.instanceId()).hasStatus(StatusEffect.POISON));
  }

  @Test
  void tickStatus_AppliesPoisonDamageAtTurnStart() {
    setup();
    CardInstance c = addCard("active_p1", "charmander");
    run("initBattleCard", Map.of("cardId", c.instanceId()));
    run("applyStatus", Map.of("targetCardId", c.instanceId(), "status", "poison", "chance", 1.0));
    int hpBefore = state.battleRoster().get(c.instanceId()).currentHp();

    run("tickStatus", Map.of("targetCardId", c.instanceId(), "skipVar", "skipTurn"));

    int hpAfter = state.battleRoster().get(c.instanceId()).currentHp();
    assertTrue(hpAfter < hpBefore, "poison should tick damage");
    assertEquals(false, state.getVariable("skipTurn"), "no paralyze, no skip");
  }

  @Test
  void switchActive_SwapsActiveAndBenchCards() {
    setup();
    CardInstance starter = addCard("active_p1", "charmander");
    CardInstance bench = addCard("bench_p1", "bulbasaur");
    run("initBattleZone", Map.of("zone", "active_p1"));
    run("initBattleZone", Map.of("zone", "bench_p1"));

    run("switchActive", Map.of(
        "activeZone", "active_p1",
        "benchZone", "bench_p1",
        "cardId", bench.instanceId()));

    assertEquals(1, state.zone("active_p1").size());
    assertEquals(bench.instanceId(), state.zone("active_p1").peekTop().instanceId());
    assertEquals(1, state.zone("bench_p1").size());
    assertEquals(starter.instanceId(), state.zone("bench_p1").peekTop().instanceId());
  }

  @Test
  void damageCard_FaintedTargetIsNoOp() {
    setup();
    CardInstance attacker = addCard("active_p1", "charmander");
    CardInstance defender = addCard("active_p2", "bulbasaur");
    run("initBattleCard", Map.of("cardId", attacker.instanceId()));
    run("initBattleCard", Map.of("cardId", defender.instanceId()));
    state.battleRoster().get(defender.instanceId()).damage(100);
    assertTrue(state.battleRoster().get(defender.instanceId()).isFainted());

    run("damageCard", Map.of(
        "targetCardId", defender.instanceId(),
        "attackerCardId", attacker.instanceId(),
        "moveType", "fire",
        "power", 40));

    assertEquals(0, state.battleRoster().get(defender.instanceId()).currentHp());
    assertFalse(state.battleRoster().get(defender.instanceId()).hasStatus(StatusEffect.BURN));
  }
}
