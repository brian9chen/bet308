package oogasalad.model.ai.poker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import org.junit.jupiter.api.Test;

class PokerPromptBuilderTest {

  private final PokerPromptBuilder builder = new PokerPromptBuilder();

  @Test
  void buildSystemMessage_Text_ReferencesHoldEmPoker() {
    String sys = builder.buildSystemMessage();
    assertNotNull(sys);
    assertTrue(sys.length() > 50);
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
    assertTrue(p.contains("--- Pre-Flop ---"));
    assertTrue(p.contains("=== YOUR LEGAL ACTIONS ==="));
    assertTrue(p.contains("fold, raise"));
    assertTrue(p.contains("if raise, include amount"));
  }

  @Test
  void buildPrompt_NullLog_ExcludesHandActionHistory() {
    String p = builder.buildPrompt(new MinimalCtx(), null, List.of("check"));
    assertFalse(p.contains("HAND ACTION HISTORY"));
  }

  @Test
  void buildPrompt_emptyLog_ExcludesHandActionHistory() {
    String p = builder.buildPrompt(new MinimalCtx(), new HandActionLog(), List.of("check"));
    assertFalse(p.contains("=== HAND ACTION HISTORY ==="));
  }

  @Test
  void buildPrompt_actionHistory_CoversAllPhaseLabelsAndDefaultPhase() {
    GameContext ctx = new MinimalCtx();
    HandActionLog log = new HandActionLog();
    log.record("p1", "bet", 10, "preFlop");
    log.record("p1", "check", "flop");
    log.record("p1", "check", "turn");
    log.record("p1", "check", "river");
    log.record("p1", "muck", "showdownX");
    String p = builder.buildPrompt(ctx, log, List.of("check"));
    assertTrue(p.contains("--- Pre-Flop ---"));
    assertTrue(p.contains("--- Flop ---"));
    assertTrue(p.contains("--- Turn ---"));
    assertTrue(p.contains("--- River ---"));
    assertTrue(p.contains("--- showdownX ---"));
  }

  @Test
  void buildPrompt_NonRaiseLegalList_OmitsRaiseAmountHint() {
    String p = builder.buildPrompt(new MinimalCtx(), null, List.of("fold", "call", "all-in"));
    assertFalse(p.contains("if raise, include amount"));
  }

  @Test
  void parseResponse_nullOrBlank_returnsNull() {
    assertNull(builder.parseResponse(null, List.of("fold")));
    assertNull(builder.parseResponse("   ", List.of("fold")));
  }

  @Test
  void parseResponse_foldSubstring_returnsFold() {
    AIDecisionResult r = builder.parseResponse("I fold", List.of("fold", "call"));
    assertNotNull(r);
    assertEquals("fold", r.action());
  }

  @Test
  void parseResponse_firstLegalMatchWins() {
    AIDecisionResult r =
        builder.parseResponse("recall something", List.of("call", "re"));
    assertNotNull(r);
    assertEquals("call", r.action());
  }

  @Test
  void parseResponse_raiseWithAmount_returnsRaiseData() {
    AIDecisionResult r =
        builder.parseResponse("I choose raise 200 please", List.of("fold", "raise", "call"));
    assertEquals("raise", r.action());
    assertEquals(200, r.actionData().get("raiseAmount"));
  }

  @Test
  void parseResponse_raiseKeywordWithoutDigits_returnsRaiseWithoutAmount() {
    AIDecisionResult r = builder.parseResponse("raise", List.of("fold", "raise"));
    assertEquals("raise", r.action());
    assertNull(r.actionData().get("raiseAmount"));
  }

  @Test
  void parseResponse_unmatchedText_returnsNull() {
    assertNull(builder.parseResponse("random text", List.of("fold", "call")));
  }

  @Test
  void parseResponse_raiseStopsDigitScanAtFirstBreak() {
    AIDecisionResult r = builder.parseResponse("raise 150x", List.of("raise"));
    assertEquals(150, r.actionData().get("raiseAmount"));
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
