package oogasalad.model.interpreter.turn;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.AiStrategy;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.TurnStructure;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.constants.GameDefaults;
import oogasalad.model.constants.PokerHandEncoding;
import oogasalad.model.runtime.ZoneState;

/**
 * Built-in AI turn strategies registered by the standard turn executor.
 *
 * @author Allen Yao
 */
final class BuiltinTurnAiStrategies {

  private static final List<TurnAiStrategyHandler> STANDARD_HANDLERS = List.of(
      handler("thresholdHit", BuiltinTurnAiStrategies::thresholdHit),
      handler("priorityMatch", BuiltinTurnAiStrategies::priorityMatch),
      handler("handScoreThreshold", BuiltinTurnAiStrategies::handScoreThreshold));

  private BuiltinTurnAiStrategies() {}

  static void registerAll(TurnAiStrategyRegistry registry) {
    STANDARD_HANDLERS.forEach(registry::register);
  }

  static List<String> standardTypes() {
    return STANDARD_HANDLERS.stream().map(TurnAiStrategyHandler::type).toList();
  }

  private static String thresholdHit(
      TurnExecutionContext ctx, TurnStructure ts, AiStrategy ai, String playerId) {
    String handZone = "hand_" + playerId;
    String thresholdParam = ai.stringParam("standAt", "$params.dealerStandThreshold");
    int threshold;
    if (thresholdParam.startsWith("$params.")) {
      String paramName = thresholdParam.substring(8);
      Object val = ctx.state().getParam(paramName);
      threshold = val instanceof Number n
          ? n.intValue()
          : GameDefaults.DEFAULT_STAND_THRESHOLD;
    } else {
      threshold = ai.intParam("standAt", GameDefaults.DEFAULT_STAND_THRESHOLD);
    }

    int total = ctx.evaluator().computeHandTotal(handZone);
    if (total < threshold && ts.turnActions().containsKey("hit")) {
      ctx.executeTurnAction(ts, "hit", playerId, Map.of());
      return "hit";
    } else if (ts.turnActions().containsKey("stand")) {
      ctx.executeTurnAction(ts, "stand", playerId, Map.of());
      return "stand";
    }
    return "";
  }

  private static String priorityMatch(
      TurnExecutionContext ctx, TurnStructure ts, AiStrategy ai, String playerId) {
    String handZone = "hand_" + playerId;
    ZoneState hand = ctx.state().zone(handZone);
    Object colorObj = ctx.state().getVariable("currentColor");
    String currentColor = colorObj != null ? String.valueOf(colorObj) : "";

    String discardPile = ai.stringParam("discardPile", "discardPile");
    ZoneState discard = ctx.state().zone(discardPile);
    String topRank = "";
    if (!discard.isEmpty()) {
      CardTemplate topTemplate = ctx.state().getCardTemplate(discard.peekTop().cardTypeId());
      if (topTemplate != null) {
        topRank = topTemplate.rank();
      }
    }

    CardInstance bestCard = null;
    for (CardInstance ci : hand.cards()) {
      CardTemplate t = ctx.state().getCardTemplate(ci.cardTypeId());
      if (t != null && currentColor.equals(t.suit())) {
        bestCard = ci;
        break;
      }
    }
    if (bestCard == null) {
      for (CardInstance ci : hand.cards()) {
        CardTemplate t = ctx.state().getCardTemplate(ci.cardTypeId());
        if (t != null && topRank.equals(t.rank())) {
          bestCard = ci;
          break;
        }
      }
    }
    if (bestCard == null) {
      for (CardInstance ci : hand.cards()) {
        CardTemplate t = ctx.state().getCardTemplate(ci.cardTypeId());
        if (t != null && "Wild".equalsIgnoreCase(t.suit())) {
          bestCard = ci;
          break;
        }
      }
    }

    if (bestCard != null && ts.turnActions().containsKey("playCard")) {
      Map<String, Object> data = new LinkedHashMap<>();
      data.put("cardId", bestCard.instanceId());
      ctx.executeTurnAction(ts, "playCard", playerId, data);

      CardTemplate played = ctx.state().getCardTemplate(bestCard.cardTypeId());
      if (played != null && "Wild".equalsIgnoreCase(played.suit())) {
        String chosenColor = ctx.evaluator().evaluate(
            "mostCommonSuit('" + handZone + "')").toString();
        ctx.state().setVariable("currentColor", chosenColor);
      }
      return "playCard";
    } else if (ts.turnActions().containsKey("drawCard")) {
      ctx.executeTurnAction(ts, "drawCard", playerId, Map.of());
      return "drawCard";
    }
    return "";
  }

  private static String handScoreThreshold(
      TurnExecutionContext ctx, TurnStructure ts, AiStrategy ai, String playerId) {
    String handZone = "hand_" + playerId;
    int threshold = ai.intParam("foldBelow", PokerHandEncoding.DEFAULT_POKER_FOLD_THRESHOLD);
    int handScore = (int) ctx.evaluator().evaluateNumber("pokerHand('" + handZone + "')");

    if (handScore < threshold && ts.turnActions().containsKey("fold")) {
      ctx.executeTurnAction(ts, "fold", playerId, Map.of());
      return "fold";
    } else if (ts.turnActions().containsKey("call")) {
      ctx.executeTurnAction(ts, "call", playerId, Map.of());
      return "call";
    }
    return "";
  }

  private static TurnAiStrategyHandler handler(String type, TurnAiStrategyApplier applier) {
    return new TurnAiStrategyHandler() {
      @Override
      public String type() {
        return type;
      }

      @Override
      public String execute(
          TurnExecutionContext ctx, TurnStructure turnStructure, AiStrategy ai, String playerId) {
        return applier.execute(ctx, turnStructure, ai, playerId);
      }
    };
  }

  @FunctionalInterface
  private interface TurnAiStrategyApplier {
    String execute(
        TurnExecutionContext ctx, TurnStructure turnStructure, AiStrategy ai, String playerId);
  }
}
