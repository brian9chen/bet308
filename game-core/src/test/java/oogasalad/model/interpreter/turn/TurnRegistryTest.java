package oogasalad.model.interpreter.turn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests the registries backing turn AI and win-condition dispatch.
 *
 * @author Allen Yao
 */
class TurnRegistryTest {

  @Test
  void aiRegistry_WithBuiltins_RegistersStandardStrategies() {
    TurnAiStrategyRegistry registry = TurnAiStrategyRegistry.withBuiltins();

    for (String type : BuiltinTurnAiStrategies.standardTypes()) {
      assertTrue(registry.contains(type), "expected strategy '" + type + "' to be registered");
    }
    assertEquals(BuiltinTurnAiStrategies.standardTypes().size(), registry.size());
  }

  @Test
  void aiRegistry_DuplicateType_ThrowsIllegalState() {
    TurnAiStrategyRegistry registry = new TurnAiStrategyRegistry();

    registry.register(new StubAiStrategy("dup"));

    assertThrows(IllegalStateException.class, () -> registry.register(new StubAiStrategy("dup")));
  }

  @Test
  void aiRegistry_UnknownType_EmptyOrFalseContains() {
    TurnAiStrategyRegistry registry = new TurnAiStrategyRegistry();

    assertTrue(registry.find("missing").isEmpty());
    assertTrue(registry.find(null).isEmpty());
    assertFalse(registry.contains("missing"));
  }

  @Test
  void winRegistry_WithBuiltins_RegistersStandardConditions() {
    TurnWinConditionRegistry registry = TurnWinConditionRegistry.withBuiltins();

    for (String type : BuiltinTurnWinConditions.standardTypes()) {
      assertTrue(registry.contains(type), "expected condition '" + type + "' to be registered");
    }
    assertEquals(BuiltinTurnWinConditions.standardTypes().size(), registry.size());
  }

  @Test
  void winRegistry_DuplicateType_ThrowsIllegalState() {
    TurnWinConditionRegistry registry = new TurnWinConditionRegistry();

    registry.register(new StubWinCondition("dup"));

    assertThrows(IllegalStateException.class, () -> registry.register(new StubWinCondition("dup")));
  }

  @Test
  void aiRegistry_registerNull_throwsNullPointer() {
    assertThrows(NullPointerException.class, () -> new TurnAiStrategyRegistry().register(null));
  }

  @Test
  void winRegistry_registerNull_throwsNullPointer() {
    assertThrows(NullPointerException.class, () -> new TurnWinConditionRegistry().register(null));
  }

  @Test
  void winRegistry_blankType_throwsIllegalArgument() {
    TurnWinConditionRegistry registry = new TurnWinConditionRegistry();
    assertThrows(
        IllegalArgumentException.class,
        () ->
            registry.register(
                new TurnWinConditionHandler() {
                  @Override
                  public String type() {
                    return " ";
                  }

                  @Override
                  public void check(
                      TurnExecutionContext ctx,
                      oogasalad.model.authoring.TurnStructure.WinCondition condition,
                      String playerId,
                      String handZone) {}
                }));
  }

  @Test
  void winRegistry_findNull_empty() {
    assertTrue(new TurnWinConditionRegistry().find(null).isEmpty());
  }

  @Test
  void winRegistry_all_isUnmodifiable() {
    TurnWinConditionRegistry registry = new TurnWinConditionRegistry();
    registry.register(new StubWinCondition("one"));
    assertThrows(UnsupportedOperationException.class, () -> registry.all().clear());
  }

  @Test
  void aiRegistry_all_isUnmodifiable() {
    TurnAiStrategyRegistry registry = new TurnAiStrategyRegistry();
    registry.register(new StubAiStrategy("a"));
    assertThrows(UnsupportedOperationException.class, () -> registry.all().clear());
  }

  @Test
  void aiRegistry_blankType_throwsIllegalArgument() {
    TurnAiStrategyRegistry registry = new TurnAiStrategyRegistry();
    assertThrows(
        IllegalArgumentException.class,
        () ->
            registry.register(
                new TurnAiStrategyHandler() {
                  @Override
                  public String type() {
                    return " ";
                  }

                  @Override
                  public String execute(
                      TurnExecutionContext ctx,
                      oogasalad.model.authoring.TurnStructure turnStructure,
                      oogasalad.model.authoring.AiStrategy ai,
                      String playerId) {
                    return "";
                  }
                }));
  }

  private record StubAiStrategy(String type) implements TurnAiStrategyHandler {
    @Override
    public String execute(
        TurnExecutionContext ctx,
        oogasalad.model.authoring.TurnStructure turnStructure,
        oogasalad.model.authoring.AiStrategy ai,
        String playerId) {
      return "";
    }
  }

  private record StubWinCondition(String type) implements TurnWinConditionHandler {
    @Override
    public void check(
        TurnExecutionContext ctx,
        oogasalad.model.authoring.TurnStructure.WinCondition condition,
        String playerId,
        String handZone) {}
  }
}
