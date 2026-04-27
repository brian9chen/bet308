package oogasalad.model.interpreter.functions;

import java.util.List;
import java.util.Map;
import oogasalad.model.runtime.PlayerState;

/**
 * Built-in expression functions registered by the standard evaluator.
 *
 * @author Allen Yao
 */
final class BuiltinExpressionFunctions {

  private static final List<ExpressionFunction> STANDARD_FUNCTIONS = List.of(
      function("handTotal", List.of("evaluate"),
          (ctx, args) -> ctx.evaluator().computeHandTotal(ctx.resolveZoneName(args.getFirst()))),
      function("count", (ctx, args) -> ctx.evaluator().countCards(ctx.resolveZoneName(args.getFirst()))),
      function("range", (ctx, args) -> ctx.evaluator().buildRange(ctx.asInt(args.getFirst()))),
      function("hasMatch", (ctx, args) -> ctx.evaluator().hasMatch(
          ctx.resolveZoneName(args.get(0)), ctx.asString(args.get(1)), ctx.asString(args.get(2)))),
      function("countMatch", (ctx, args) -> ctx.evaluator().countMatch(
          ctx.resolveZoneName(args.get(0)), ctx.asString(args.get(1)), ctx.asString(args.get(2)))),
      function("topCardProp", (ctx, args) -> ctx.evaluator().topCardProp(
          ctx.resolveZoneName(args.get(0)), ctx.asString(args.get(1)))),
      function("hasGroup", (ctx, args) -> ctx.evaluator().hasGroup(
          ctx.resolveZoneName(args.get(0)), ctx.asInt(args.get(1)))),
      function("findGroupRank", (ctx, args) -> ctx.evaluator().findGroupRank(
          ctx.resolveZoneName(args.get(0)), ctx.asInt(args.get(1)))),
      function("min", (ctx, args) -> Math.min(ctx.asDouble(args.get(0)), ctx.asDouble(args.get(1)))),
      function("max", (ctx, args) -> Math.max(ctx.asDouble(args.get(0)), ctx.asDouble(args.get(1)))),
      function("playerCount", (ctx, args) -> ctx.evaluator().playerCount()),
      function("playerAt", (ctx, args) -> ctx.evaluator().playerAt(ctx.asInt(args.getFirst()))),
      function("pokerHand", (ctx, args) ->
          ctx.evaluator().evaluatePokerHand(ctx.resolveZoneName(args.getFirst()))),
      function("bestPokerHand", (ctx, args) -> ctx.evaluator().bestPokerHand(
          ctx.resolveZoneName(args.get(0)), ctx.resolveZoneName(args.get(1)))),
      function("activePlayers", (ctx, args) -> ctx.evaluator().countActivePlayers()),
      function("activePlayerList", (ctx, args) -> ctx.evaluator().getActivePlayerList()),
      function("pool", (ctx, args) -> ctx.state().poolValue(ctx.asString(args.getFirst()))),
      function("concat", (ctx, args) -> ctx.asString(args.get(0)) + ctx.asString(args.get(1))),
      function("findMatch", (ctx, args) -> ctx.evaluator().findMatch(
          ctx.resolveZoneName(args.get(0)), ctx.asString(args.get(1)), ctx.asString(args.get(2)))),
      function("mostCommonSuit", (ctx, args) ->
          ctx.evaluator().mostCommonSuit(ctx.resolveZoneName(args.getFirst()))),
      function("playerProp", BuiltinExpressionFunctions::playerProp));

  private BuiltinExpressionFunctions() {}

  static void registerAll(ExpressionFunctionRegistry registry) {
    STANDARD_FUNCTIONS.forEach(registry::register);
    BuiltinPokemonFunctions.functions().forEach(registry::register);
  }

  static List<String> standardFunctionNames() {
    List<String> names = new java.util.ArrayList<>();
    java.util.stream.Stream.concat(
            STANDARD_FUNCTIONS.stream(), BuiltinPokemonFunctions.functions().stream())
        .forEach(function -> {
          names.add(function.id());
          names.addAll(function.aliases());
        });
    return List.copyOf(names);
  }

  private static Object playerProp(ExpressionFunctionContext ctx, List<Object> args) {
    String pid = ctx.asString(args.get(0));
    String prop = ctx.asString(args.get(1));
    PlayerState target = ctx.state().players().get(pid);
    return target != null ? ctx.evaluator().getPlayerProperty(target, prop) : null;
  }

  private static ExpressionFunction function(String id, ExpressionFunctionApplier applier) {
    return function(id, List.of(), applier);
  }

  private static ExpressionFunction function(
      String id, List<String> aliases, ExpressionFunctionApplier applier) {
    return new ExpressionFunction() {
      @Override
      public String id() {
        return id;
      }

      @Override
      public List<String> aliases() {
        return aliases;
      }

      @Override
      public Object apply(ExpressionFunctionContext ctx, List<Object> args) {
        return applier.apply(ctx, args);
      }
    };
  }

  @FunctionalInterface
  private interface ExpressionFunctionApplier {
    Object apply(ExpressionFunctionContext ctx, List<Object> args);
  }
}
