package oogasalad.model.interpreter.turn;

import java.util.List;
import oogasalad.model.authoring.TurnStructure;

/**
 * Built-in win-condition handlers registered by the standard turn executor.
 *
 * @author Allen Yao
 */
final class BuiltinTurnWinConditions {

  private static final List<TurnWinConditionHandler> STANDARD_HANDLERS = List.of(
      handler("emptyHand", BuiltinTurnWinConditions::emptyHand));

  private BuiltinTurnWinConditions() {}

  static void registerAll(TurnWinConditionRegistry registry) {
    STANDARD_HANDLERS.forEach(registry::register);
  }

  static List<String> standardTypes() {
    return STANDARD_HANDLERS.stream().map(TurnWinConditionHandler::type).toList();
  }

  private static void emptyHand(
      TurnExecutionContext ctx,
      TurnStructure.WinCondition condition,
      String playerId,
      String handZone) {
    if (ctx.state().zone(handZone).isEmpty()) {
      ctx.state().setVariable("gameOver", true);
      ctx.state().setVariable("winnerPlayer", playerId);
    }
  }

  private static TurnWinConditionHandler handler(String type, TurnWinConditionApplier applier) {
    return new TurnWinConditionHandler() {
      @Override
      public String type() {
        return type;
      }

      @Override
      public void check(
          TurnExecutionContext ctx,
          TurnStructure.WinCondition condition,
          String playerId,
          String handZone) {
        applier.check(ctx, condition, playerId, handZone);
      }
    };
  }

  @FunctionalInterface
  private interface TurnWinConditionApplier {
    void check(
        TurnExecutionContext ctx,
        TurnStructure.WinCondition condition,
        String playerId,
        String handZone);
  }
}
