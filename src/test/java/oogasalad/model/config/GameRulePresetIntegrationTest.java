package oogasalad.model.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import oogasalad.model.config.authoring.CustomGameDefinition;
import oogasalad.model.config.authoring.CustomGameDefinitionValidator;
import oogasalad.model.config.authoring.GameCapability;
import oogasalad.model.engine.GameEngine;
import oogasalad.model.rules.GamePhase;
import oogasalad.util.JSONLoader;
import org.junit.jupiter.api.Test;

/**
 * Integration coverage for composable game presets and authoring capability validation.
 *
 * @author Allen Yao
 */
class GameRulePresetIntegrationTest {

  @Test
  void blackjackPreset_fromFactoryLoadsAndStartsInBetting() {
    GameFactory factory = new GameFactory(new JSONLoader());
    GameEngine engine = factory.createEngine(
        Path.of("data/games/blackjack.json").toAbsolutePath().toString(), List.of("P1"), 1000);

    assertEquals("blackjack", engine.rules().gameId());
    assertEquals(FlowComponents.BLACKJACK_TURN_FLOW, engine.assemblyDescriptor().flowComponent());
    assertEquals(BettingComponents.STANDARD_BETTING, engine.assemblyDescriptor().bettingComponent());
    assertEquals(WinConditionComponents.DEALER_TOTAL_COMPARISON,
        engine.assemblyDescriptor().winConditionComponent());
    assertEquals(DealComponents.BLACKJACK_DEAL, engine.assemblyDescriptor().dealComponent());
    assertEquals(ActionComponents.BLACKJACK_ACTION_FLOW, engine.assemblyDescriptor().actionComponent());
    assertEquals(SettlementComponents.BLACKJACK_PAYOUT, engine.assemblyDescriptor().settlementComponent());
    assertEquals(GamePhase.BETTING, engine.getState().phase());
    assertTrue(engine.getState().shoe().size() > 0);
  }

  @Test
  void pokerPreset_fromFactoryLoadsAndStartsInBetting() {
    GameFactory factory = new GameFactory(new JSONLoader());
    GameEngine engine = factory.createEngine(
        Path.of("data/games/poker.json").toAbsolutePath().toString(), List.of("P1", "P2"), 1000);

    assertEquals("texas_holdem", engine.rules().gameId());
    assertEquals(FlowComponents.POKER_STREET_FLOW, engine.assemblyDescriptor().flowComponent());
    assertEquals(BettingComponents.STANDARD_BETTING, engine.assemblyDescriptor().bettingComponent());
    assertEquals(WinConditionComponents.HAND_RANKING, engine.assemblyDescriptor().winConditionComponent());
    assertEquals(DealComponents.POKER_STREET_DEAL, engine.assemblyDescriptor().dealComponent());
    assertEquals(ActionComponents.POKER_STREET_ACTION_FLOW, engine.assemblyDescriptor().actionComponent());
    assertEquals(SettlementComponents.POKER_POT_SETTLEMENT, engine.assemblyDescriptor().settlementComponent());
    assertEquals(GamePhase.PRE_FLOP, engine.getState().phase());
  }

  @Test
  void unoPreset_fromFactoryLoadsAndStartsInPlayingWithCards() {
    GameFactory factory = new GameFactory(new JSONLoader());
    GameEngine engine = factory.createEngine(
        Path.of("data/games/uno.json").toAbsolutePath().toString(), List.of("P1", "P2"), 1000);

    assertEquals("uno", engine.rules().gameId());
    assertEquals(FlowComponents.UNO_TURN_FLOW, engine.assemblyDescriptor().flowComponent());
    assertEquals(BettingComponents.NO_BETTING, engine.assemblyDescriptor().bettingComponent());
    assertEquals(WinConditionComponents.EMPTY_HAND, engine.assemblyDescriptor().winConditionComponent());
    assertEquals(DealComponents.UNO_RACE_DEAL, engine.assemblyDescriptor().dealComponent());
    assertEquals(ActionComponents.UNO_RACE_ACTION_FLOW, engine.assemblyDescriptor().actionComponent());
    assertEquals(SettlementComponents.ZERO_SUM_SCORE, engine.assemblyDescriptor().settlementComponent());
    assertEquals(GamePhase.PLAYING, engine.getState().phase());
    assertEquals(7, engine.getState().playerHand("P1").size());
    assertEquals(7, engine.getState().playerHand("P2").size());
  }

  @Test
  void authoringDefinition_validPokerLikeCompositionHasNoIssues() {
    CustomGameDefinition definition =
        new CustomGameDefinition(
            "custom-poker-like",
            java.util.Set.of(
                GameCapability.BETTABLE,
                GameCapability.FOLDABLE,
                GameCapability.WIN_HAND_RANKING),
            java.util.Map.of());

    List<String> issues = CustomGameDefinitionValidator.validate(definition);

    assertTrue(issues.isEmpty());
  }

  @Test
  void authoringDefinition_invalidMixReportsCompatibilityErrors() {
    CustomGameDefinition definition =
        new CustomGameDefinition(
            "invalid-mix",
            java.util.Set.of(
                GameCapability.FOLDABLE,
                GameCapability.CALL_UNO,
                GameCapability.WIN_HAND_TOTAL,
                GameCapability.WIN_EMPTY_HAND),
            java.util.Map.of());

    List<String> issues = CustomGameDefinitionValidator.validate(definition);

    assertFalse(issues.isEmpty());
    assertTrue(issues.stream().anyMatch(msg -> msg.contains("FOLDABLE requires BETTABLE")));
    assertTrue(issues.stream().anyMatch(msg -> msg.contains("CALL_UNO requires DRAW_PLAY")));
    assertTrue(issues.stream().anyMatch(msg -> msg.contains("Exactly one win condition")));
  }
}
