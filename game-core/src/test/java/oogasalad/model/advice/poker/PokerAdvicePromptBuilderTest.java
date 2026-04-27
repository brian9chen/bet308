package oogasalad.model.advice.poker;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.poker.PokerGameContext;
import org.junit.jupiter.api.Test;

class PokerAdvicePromptBuilderTest {

  private final PokerAdvicePromptBuilder builder = new PokerAdvicePromptBuilder();

  private static PokerGameContext sampleContext() {
    return new PokerGameContext.Builder()
        .activePlayerId("hero")
        .currentPhase("river")
        .allPlayerIds(List.of("hero", "vil"))
        .balance("hero", 100)
        .balance("vil", 200)
        .currentBet("hero", 0)
        .currentBet("vil", 10)
        .foldedPlayers(Set.of())
        .holeCards(List.of("A of Spades"))
        .communityCards(List.of("K of Hearts"))
        .pot(30)
        .currentBetToMatch(10)
        .smallBlind(1)
        .bigBlind(2)
        .dealerButtonIndex(0)
        .humanPlayerIds(Set.of("vil"))
        .build();
  }

  @Test
  void buildSystemMessage_containsRaiseFieldGuidance() {
    String sys = builder.buildSystemMessage();
    assertTrue(sys.contains("raiseAmount"));
    assertTrue(sys.contains("suggestedAction"));
    assertTrue(sys.contains("Texas Hold'em"));
  }

  @Test
  void buildPrompt_nullContext_throws() {
    assertThrows(NullPointerException.class,
        () -> builder.buildPrompt(null, new HandActionLog(), List.of("fold")));
  }

  @Test
  void buildPrompt_nullLegalActions_throws() {
    assertThrows(NullPointerException.class,
        () -> builder.buildPrompt(sampleContext(), new HandActionLog(), null));
  }

  @Test
  void buildPrompt_includesStateFragmentAndLegalActions() {
    String prompt =
        builder.buildPrompt(sampleContext(), new HandActionLog(), List.of("fold", "call"));
    assertTrue(prompt.contains("=== GAME STATE ==="));
    assertTrue(prompt.contains("A of Spades"));
    assertTrue(prompt.contains("=== YOUR LEGAL ACTIONS ==="));
    assertTrue(prompt.contains("fold, call"));
    assertTrue(prompt.contains("Provide the best recommendation now in valid JSON only."));
  }

  @Test
  void buildPrompt_actionHistory_groupsByPhaseHeaders() {
    HandActionLog log = new HandActionLog();
    log.record("vil", "raise", 20, "preFlop");
    log.record("hero", "call", "preFlop");
    log.record("vil", "check", "flop");

    String prompt = builder.buildPrompt(sampleContext(), log, List.of("check"));

    assertTrue(prompt.contains("=== HAND ACTION HISTORY ==="));
    assertTrue(prompt.contains("--- Pre-Flop ---"));
    assertTrue(prompt.contains("--- Flop ---"));
    assertTrue(prompt.contains("Human player raise 20"));
    assertTrue(prompt.contains("hero call"));
    assertTrue(prompt.contains("Human player check"));
  }

  @Test
  void buildPrompt_unknownPhase_usesRawPhaseInHeader() {
    HandActionLog log = new HandActionLog();
    log.record("hero", "bet", 5, "customStreet");

    String prompt = builder.buildPrompt(sampleContext(), log, List.of("fold"));

    assertTrue(prompt.contains("--- customStreet ---"));
  }

  @Test
  void buildPrompt_actionHistory_formatsTurnAndRiverHeaders() {
    HandActionLog log = new HandActionLog();
    log.record("hero", "check", "turn");
    log.record("vil", "bet", 40, "river");

    String prompt = builder.buildPrompt(sampleContext(), log, List.of("fold"));

    assertTrue(prompt.contains("--- Turn ---"));
    assertTrue(prompt.contains("--- River ---"));
    assertTrue(prompt.contains("hero check"));
    assertTrue(prompt.contains("Human player bet 40"));
  }
}
