package oogasalad.model.uno.config;

import java.util.Collections;
import java.util.List;

/**
 * Data-oriented UNO variant configuration: participants, deck, actions, and policy hooks.
 *
 * @param minParticipants     minimum seats
 * @param maxParticipants     maximum seats
 * @param roles               participant role ids (e.g. {@code UNOPlayer})
 * @param deck                deck specification
 * @param actions             declarative action definitions
 * @param initPolicies        setup-time policies
 * @param turnPolicies        turn-order policies
 * @param gameEndConditions   when the match ends
 * @param winningPolicies     how a winner is chosen
 */
public record UNOConfig(
    int minParticipants,
    int maxParticipants,
    List<String> roles,
    List<CardDef> deck,
    List<ActionDef> actions,
    List<InitPolicy> initPolicies,
    List<TurnPolicyKind> turnPolicies,
    List<GameEndPolicyKind> gameEndConditions,
    List<WinningPolicyKind> winningPolicies) {

  public UNOConfig {
    roles = roles != null ? List.copyOf(roles) : List.of();
    deck = deck != null ? List.copyOf(deck) : List.of();
    actions = actions != null ? List.copyOf(actions) : List.of();
    initPolicies = initPolicies != null ? List.copyOf(initPolicies) : List.of();
    turnPolicies = turnPolicies != null ? List.copyOf(turnPolicies) : List.of();
    gameEndConditions =
        gameEndConditions != null ? List.copyOf(gameEndConditions) : List.of();
    winningPolicies =
        winningPolicies != null ? List.copyOf(winningPolicies) : List.of();
  }

  /** Empty placeholder configuration for wiring tests. */
  public static UNOConfig placeholder() {
    return new UNOConfig(
        2,
        10,
        List.of("UNOPlayer"),
        List.of(),
        List.of(),
        List.of(InitPolicy.PLACEHOLDER),
        List.of(TurnPolicyKind.PLACEHOLDER),
        List.of(GameEndPolicyKind.PLACEHOLDER),
        List.of(WinningPolicyKind.PLACEHOLDER));
  }
}
