package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * @author Brian Chen
 */
class AlwaysCallEngineTest {

  private final AlwaysCallEngine engine = new AlwaysCallEngine();

  @Test
  void decideAction_LegalListIncludesCall_PrefersCall() {
    AIDecisionResult r = engine.decideAction(
        new StubGameContext(), new HandActionLog(), List.of("fold", "call", "raise"));
    assertEquals("call", r.action());
  }

  @Test
  void decideAction_LegalListHasCheckNotCall_PrefersCheck() {
    AIDecisionResult r = engine.decideAction(
        new StubGameContext(), new HandActionLog(), List.of("fold", "check", "bet"));
    assertEquals("check", r.action());
  }

  @Test
  void decideAction_NoCallOrCheck_ReturnsFirstLegalAction() {
    AIDecisionResult r = engine.decideAction(
        new StubGameContext(), new HandActionLog(), List.of("fold", "raise"));
    assertEquals("fold", r.action());
  }

  @Test
  void decideAction_EmptyLegalActions_ThrowsIllegalArgument() {
    assertThrows(IllegalArgumentException.class,
        () -> engine.decideAction(new StubGameContext(), new HandActionLog(), List.of()));
  }

  @Test
  void decideAction_NullGameContext_ThrowsNullPointer() {
    assertThrows(NullPointerException.class,
        () -> engine.decideAction(null, new HandActionLog(), List.of("call")));
  }

  /** Minimal {@link GameContext} for engine tests. */
  private static final class StubGameContext implements GameContext {
    @Override
    public String gameType() {
      return "stub";
    }

    @Override
    public String activePlayerId() {
      return "p0";
    }

    @Override
    public String currentPhase() {
      return "preFlop";
    }

    @Override
    public List<String> allPlayerIds() {
      return List.of("p0");
    }

    @Override
    public Map<String, Integer> playerBalances() {
      return Map.of("p0", 100);
    }

    @Override
    public String toPromptFragment() {
      return "";
    }
  }
}
