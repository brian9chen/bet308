package oogasalad.model.config.assembly;

import oogasalad.model.config.BlackjackRuleConfig;
import oogasalad.model.config.BlackjackRuleConfigMapper;
import oogasalad.model.config.BettingComponents;
import oogasalad.model.config.FlowRuntimeDefinition;
import oogasalad.model.config.GameConfig;
import oogasalad.model.config.SettlementComponents;
import oogasalad.model.config.WinConditionComponents;
import oogasalad.model.config.assembly.components.DealerComparisonFlowBuilder;
import oogasalad.model.rules.composable.ComposableGameRules;
import oogasalad.model.rules.GameRules;
import oogasalad.util.JSONLoader;

/**
 * Assembly definition for dealer-comparison style games (blackjack-like).
 *
 * @author Allen Yao
 */
public final class DealerComparisonRulesDefinition implements RulesAssemblyDefinition {

  @Override
  public GameRules assemble(GameConfig config, JSONLoader loader) {
    if (config.blackjack() == null) {
      throw new IllegalArgumentException("Dealer comparison flow requires a 'blackjack' section");
    }
    BlackjackRuleConfig ruleConfig = BlackjackRuleConfigMapper.fromGameConfig(config, loader);
    FlowRuntimeDefinition flowRuntime = DealerComparisonFlowBuilder.createFlowRuntime(
        ruleConfig,
        BettingComponents.resolve(config.components().bettingComponent()),
        config.components().dealComponent(),
        config.components().actionComponent());
    return new ComposableGameRules(
        flowRuntime.gameId(),
        flowRuntime.dealPolicy(),
        flowRuntime.actionCapability(),
        WinConditionComponents.resolve(config.components().winConditionComponent(), config, loader),
        SettlementComponents.resolve(config.components().settlementComponent(), config, loader));
  }
}
