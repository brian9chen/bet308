package oogasalad.model.uno;

import java.util.Objects;
import java.util.Random;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.ValidationResult;
import oogasalad.model.uno.config.UNOConfig;

/**
 * UNO rules implementation; skeleton rejects all actions until table wiring (TODO 2) and gameplay
 * logic land.
 *
 * <p>Intended flow: start of turn {@link oogasalad.model.uno.flow.UnoFlowStep#CHECK_TAG_EFFECT},
 * then {@link oogasalad.model.uno.flow.UnoFlowStep#MUST_PLAY_CARD} / draw transitions.
 */
public final class UnoRules implements GameRules {

  private final String gameId;
  private final UNOConfig config;

  public UnoRules(String gameId, UNOConfig config) {
    this.gameId = Objects.requireNonNull(gameId, "gameId");
    this.config = Objects.requireNonNull(config, "config");
  }

  public UNOConfig config() {
    return config;
  }

  @Override
  public String gameId() {
    return gameId;
  }

  @Override
  public void setupTable(GameTable state, Random random) {
    Objects.requireNonNull(state, "state");
    Objects.requireNonNull(random, "random");
    // TODO: shuffle draw pile, deal, set TurnManager / phase
  }

  @Override
  public ValidationResult validateAction(GameAction action, GameTable state) {
    Objects.requireNonNull(action, "action");
    Objects.requireNonNull(state, "state");
    return ValidationResult.invalid("UNO rules not implemented");
  }

  @Override
  public void applyAction(GameAction action, GameTable state) {
    Objects.requireNonNull(action, "action");
    Objects.requireNonNull(state, "state");
    // TODO: mutate UnoRulesTableState / TurnManager / tags
  }

  @Override
  public void resolveRound(GameTable state) {
    Objects.requireNonNull(state, "state");
    // TODO: scoring or hand-end if rounds differ from game end
  }
}
