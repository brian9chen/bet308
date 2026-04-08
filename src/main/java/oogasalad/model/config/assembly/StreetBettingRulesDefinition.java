package oogasalad.model.config.assembly;

import oogasalad.model.config.GameConfig;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.poker.PokerRules;
import oogasalad.util.JSONLoader;

/**
 * Assembly definition for street-based betting games (hold'em-like).
 *
 * @author Allen Yao
 */
public final class StreetBettingRulesDefinition implements RulesAssemblyDefinition {

  @Override
  public GameRules assemble(GameConfig config, JSONLoader loader) {
    if (config.poker() == null) {
      throw new IllegalArgumentException("Street betting flow requires a 'poker' section");
    }
    GameConfig.Poker poker = config.poker();
    String gameId = (config.gameId() != null && !config.gameId().isBlank()) ? config.gameId() : "poker";
    return new PokerRules(
        gameId,
        poker.smallBlind(),
        poker.bigBlind(),
        poker.holeCardCount(),
        poker.communityCardCount());
  }
}
