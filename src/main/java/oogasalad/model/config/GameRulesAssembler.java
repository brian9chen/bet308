package oogasalad.model.config;

import java.util.Objects;
import oogasalad.model.rules.GameRules;
import oogasalad.util.JSONLoader;

/**
 * Single registry-driven assembler for game rules from config-declared components.
 *
 * @author Allen Yao
 */
public final class GameRulesAssembler {

  private GameRulesAssembler() {}

  public static GameRules assemble(GameConfig config, JSONLoader loader) {
    return assembleGame(config, loader).rules();
  }

  public static AssembledGameRules assembleGame(GameConfig config, JSONLoader loader) {
    Objects.requireNonNull(config, "config");
    Objects.requireNonNull(loader, "loader");
    GameAssemblyDescriptor descriptor = resolveDescriptor(config, loader);
    GameRules rules = FlowComponents.resolveFlow(descriptor.flowComponent()).assemble(config, loader);
    return new AssembledGameRules(rules, descriptor);
  }

  private static GameAssemblyDescriptor resolveDescriptor(GameConfig config, JSONLoader loader) {
    GameConfig.Components components = requireComponents(config);
    String flowComponent = requireComponentId(components.flowComponent(), "flowComponent");
    String winConditionComponent =
        requireComponentId(components.winConditionComponent(), "winConditionComponent");
    String settlementComponent =
        requireComponentId(components.settlementComponent(), "settlementComponent");
    String dealComponent = requireComponentId(components.dealComponent(), "dealComponent");
    String actionComponent = requireComponentId(components.actionComponent(), "actionComponent");
    String bettingComponent = components.bettingComponent();
    if (bettingComponent == null || bettingComponent.isBlank()) {
      bettingComponent = BettingComponents.NO_BETTING;
    }
    WinConditionComponents.resolve(winConditionComponent, config, loader);
    SettlementComponents.resolve(settlementComponent, config, loader);
    DealComponents.validateForFlow(flowComponent, dealComponent);
    ActionComponents.validateForFlow(flowComponent, actionComponent);
    BettingComponents.resolve(bettingComponent);
    String gameId = (config.gameId() == null || config.gameId().isBlank()) ? "game" : config.gameId();
    return new GameAssemblyDescriptor(
        gameId,
        flowComponent,
        bettingComponent,
        winConditionComponent,
        dealComponent,
        actionComponent,
        settlementComponent);
  }

  private static GameConfig.Components requireComponents(GameConfig config) {
    if (config.components() == null) {
      throw new IllegalArgumentException("Game config must declare a components section");
    }
    return config.components();
  }

  private static String requireComponentId(String id, String name) {
    if (id == null || id.isBlank()) {
      throw new IllegalArgumentException("Game config must declare components." + name);
    }
    return id;
  }
}
