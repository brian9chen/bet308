package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import oogasalad.model.ai.poker.PokerPromptBuilder;
import org.junit.jupiter.api.Test;

/**
 * @author Brian Chen
 */
class PokerPromptBuilderTest {

  private final PokerPromptBuilder builder = new PokerPromptBuilder();

  @Test
  void buildSystemMessage_Text_ReferencesHoldEmPoker() {
    String sys = builder.buildSystemMessage();
    assertTrue(sys != null && sys.length() > 50);
    assertTrue(sys.contains("Texas Hold'em"));
  }

  @Test
  void buildPrompt_NullContextOrNullActions_ThrowsNullPointer() {
    HandActionLog log = new HandActionLog();
    assertThrows(NullPointerException.class,
        () -> builder.buildPrompt(null, log, List.of("call")));
    assertThrows(NullPointerException.class,
        () -> builder.buildPrompt(new MinimalCtx(), log, null));
  }

  @Test
  void buildPrompt_ContextLogAndActions_IncludesStateHistoryAndList() {
    GameContext ctx = new MinimalCtx();
    HandActionLog log = new HandActionLog();
    log.record("You", "call", 20, "preFlop");
    String p = builder.buildPrompt(ctx, log, List.of("fold", "raise"));
    assertTrue(p.contains("=== GAME STATE ==="));
    assertTrue(p.contains("frag"));
    assertTrue(p.contains("=== HAND ACTION HISTORY ==="));
    assertTrue(p.contains("Human player"));
    assertTrue(p.contains("=== YOUR LEGAL ACTIONS ==="));
    assertTrue(p.contains("fold, raise"));
    assertTrue(p.contains("raise 200"));
  }

  @Test
  void buildPrompt_NullLog_ExcludesHandActionHistory() {
    String p = builder.buildPrompt(new MinimalCtx(), null, List.of("check"));
    assertFalse(p.contains("HAND ACTION HISTORY"));
  }

  private static final class MinimalCtx implements GameContext {
    @Override
    public String gameType() {
      return "poker";
    }

    @Override
    public String activePlayerId() {
      return "p1";
    }

    @Override
    public String currentPhase() {
      return "flop";
    }

    @Override
    public List<String> allPlayerIds() {
      return List.of("p1", "p2");
    }

    @Override
    public Map<String, Integer> playerBalances() {
      return Map.of("p1", 100, "p2", 100);
    }

    @Override
    public String toPromptFragment() {
      return "frag";
    }
  }
}
