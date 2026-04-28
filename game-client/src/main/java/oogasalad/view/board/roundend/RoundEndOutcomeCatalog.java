package oogasalad.view.board.roundend;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Registry of round-end popup outcomes. Adding a new supported token is done by extending the
 * default spec list only here (or by constructing a custom catalog for tests or alternate games).
 *
 * @author Michael Setji
 */
public final class RoundEndOutcomeCatalog {

  private static final RoundEndOutcomeCatalog DEFAULTS =
      new RoundEndOutcomeCatalog(
          List.of(
              new RoundEndOutcomeSpec("WIN", "win.png", "outcome.win", "table-round-end-win"),
              new RoundEndOutcomeSpec("WIN_BOTH", "win.png", "outcome.win.both", "table-round-end-win"),
              new RoundEndOutcomeSpec("WIN_BOARD1", "win.png", "outcome.win.board1", "table-round-end-win"),
              new RoundEndOutcomeSpec("WIN_BOARD2", "win.png", "outcome.win.board2", "table-round-end-win"),
              new RoundEndOutcomeSpec("LOSE", "lose.png", "outcome.lose", "table-round-end-lose"),
              new RoundEndOutcomeSpec("PUSH", "push.png", "outcome.push", "table-round-end-push"),
              new RoundEndOutcomeSpec("BUST", "bust.png", "outcome.bust", "table-round-end-bust"),
              new RoundEndOutcomeSpec("FOLD", "fold.png", "outcome.fold", "table-round-end-fold")));

  private final List<RoundEndOutcomeSpec> orderedSpecs;
  private final Map<String, RoundEndOutcomeSpec> byToken;
  private final List<String> bannerStyleClasses;

  /**
   * @param specs ordered list; engine tokens must be unique
   */
  public RoundEndOutcomeCatalog(List<RoundEndOutcomeSpec> specs) {
    Objects.requireNonNull(specs, "specs");
    if (specs.isEmpty()) {
      throw new IllegalArgumentException("specs must not be empty");
    }
    Map<String, RoundEndOutcomeSpec> map = new LinkedHashMap<>();
    for (RoundEndOutcomeSpec s : specs) {
      if (map.put(s.engineToken(), s) != null) {
        throw new IllegalArgumentException("duplicate engine token: " + s.engineToken());
      }
    }
    this.orderedSpecs = List.copyOf(specs);
    this.byToken = Map.copyOf(map);
    List<String> styles = new ArrayList<>();
    for (RoundEndOutcomeSpec s : orderedSpecs) {
      styles.add(s.bannerStyleClass());
    }
    this.bannerStyleClasses = Collections.unmodifiableList(styles);
  }

  public static RoundEndOutcomeCatalog defaults() {
    return DEFAULTS;
  }

  public boolean isOverlayResult(String engineToken) {
    return engineToken != null && byToken.containsKey(engineToken);
  }

  public Optional<RoundEndOutcomeSpec> spec(String engineToken) {
    return Optional.ofNullable(byToken.get(engineToken));
  }

  public List<RoundEndOutcomeSpec> specs() {
    return orderedSpecs;
  }

  /** All banner style classes, for clearing prior styling on the text fallback. */
  public List<String> bannerStyleClasses() {
    return bannerStyleClasses;
  }
}
