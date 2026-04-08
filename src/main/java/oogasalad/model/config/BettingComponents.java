package oogasalad.model.config;

import java.util.Objects;
import oogasalad.model.rules.composable.BettingComponent;
import oogasalad.model.rules.composable.NoBettingComponent;
import oogasalad.model.rules.composable.StandardBettingComponent;

/**
 * Betting component ids and resolver.
 */
public final class BettingComponents {

  public static final String STANDARD_BETTING = "standard-betting";
  public static final String NO_BETTING = "no-betting";

  private BettingComponents() {}

  public static BettingComponent resolve(String componentId) {
    Objects.requireNonNull(componentId, "componentId");
    return switch (componentId) {
      case STANDARD_BETTING -> new StandardBettingComponent();
      case NO_BETTING -> new NoBettingComponent();
      default -> throw new IllegalArgumentException("Unknown betting component: " + componentId);
    };
  }
}

