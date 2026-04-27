package oogasalad.model.ai.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import oogasalad.model.ai.AIDecisionEngine;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.AlwaysCallEngine;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.llm.LLMClient.LLMException;
import org.junit.jupiter.api.Test;

/**
 * @author Brian Chen
 */
class LLMDecisionEngineTest {

  private final GameContext ctx = new MinimalGameContext();
  private final HandActionLog log = new HandActionLog();

  @Test
  void decideAction_NoSystemMessage_SingleStringCompleteYieldsCall() throws LLMException {
    PromptBuilder pb = mock(PromptBuilder.class);
    LLMClient client = mock(LLMClient.class);
    when(pb.buildSystemMessage()).thenReturn(null);
    when(pb.buildPrompt(any(), any(), any())).thenReturn("u");
    when(pb.parseResponse(any(), any())).thenReturn(AIDecisionResult.of("call"));
    when(client.complete(eq("u"))).thenReturn("I think call is best");

    LLMDecisionEngine engine = new LLMDecisionEngine(pb, client);
    AIDecisionResult r = engine.decideAction(ctx, log, List.of("fold", "call"));
    assertEquals("call", r.action());
    verify(client).complete(eq("u"));
  }

  @Test
  void decideAction_SystemMessagePresent_UsesTwoArgComplete() throws LLMException {
    PromptBuilder pb = mock(PromptBuilder.class);
    LLMClient client = mock(LLMClient.class);
    when(pb.buildSystemMessage()).thenReturn("SYS");
    when(pb.buildPrompt(any(), any(), any())).thenReturn("USR");
    when(pb.parseResponse(any(), any())).thenReturn(AIDecisionResult.of("fold"));
    when(client.complete(eq("SYS"), eq("USR"))).thenReturn("fold");

    LLMDecisionEngine engine = new LLMDecisionEngine(pb, client);
    AIDecisionResult r = engine.decideAction(ctx, log, List.of("fold", "call"));
    assertEquals("fold", r.action());
  }

  @Test
  void decideAction_ParseReturnsRaise_PropagatesAmountInData() throws LLMException {
    PromptBuilder pb = mock(PromptBuilder.class);
    LLMClient client = mock(LLMClient.class);
    when(pb.buildSystemMessage()).thenReturn(null);
    when(pb.buildPrompt(any(), any(), any())).thenReturn("u");
    when(pb.parseResponse(any(), any()))
        .thenReturn(AIDecisionResult.withData("raise", Map.of("raiseAmount", 250)));
    when(client.complete(any())).thenReturn("raise 250");

    LLMDecisionEngine engine = new LLMDecisionEngine(pb, client);
    AIDecisionResult r = engine.decideAction(ctx, log, List.of("fold", "raise"));
    assertEquals("raise", r.action());
    assertEquals(250, r.actionData().get("raiseAmount"));
  }

  @Test
  void decideAction_LlmExceptionFromClient_DelegatesToFallbackEngine() throws LLMException {
    PromptBuilder pb = mock(PromptBuilder.class);
    LLMClient client = mock(LLMClient.class);
    AIDecisionEngine fallback = mock(AIDecisionEngine.class);
    when(pb.buildSystemMessage()).thenReturn(null);
    when(pb.buildPrompt(any(), any(), any())).thenReturn("u");
    when(client.complete(any())).thenThrow(new LLMException("network"));
    when(fallback.decideAction(any(), any(), any())).thenReturn(AIDecisionResult.of("check"));

    LLMDecisionEngine engine = new LLMDecisionEngine(pb, client, fallback);
    AIDecisionResult r = engine.decideAction(ctx, log, List.of("fold", "check"));
    assertEquals("check", r.action());
    verify(fallback).decideAction(eq(ctx), eq(log), eq(List.of("fold", "check")));
  }

  @Test
  void decideAction_EmptyLegalList_ThrowsIllegalArgument() {
    LLMDecisionEngine engine = new LLMDecisionEngine(mock(PromptBuilder.class), mock(LLMClient.class));
    assertThrows(IllegalArgumentException.class,
        () -> engine.decideAction(ctx, log, List.of()));
  }

  @Test
  void decideAction_NullContext_ThrowsNullPointer() {
    LLMDecisionEngine engine =
        new LLMDecisionEngine(mock(PromptBuilder.class), mock(LLMClient.class));
    assertThrows(NullPointerException.class,
        () -> engine.decideAction(null, log, List.of("call")));
  }

  @Test
  void decideAction_NullLegalActions_ThrowsNullPointer() {
    LLMDecisionEngine engine =
        new LLMDecisionEngine(mock(PromptBuilder.class), mock(LLMClient.class));
    assertThrows(NullPointerException.class, () -> engine.decideAction(ctx, log, null));
  }

  @Test
  void constructor_nullPromptBuilder_throws() {
    assertThrows(
        NullPointerException.class, () -> new LLMDecisionEngine(null, mock(LLMClient.class)));
  }

  @Test
  void constructor_nullClient_throws() {
    assertThrows(
        NullPointerException.class, () -> new LLMDecisionEngine(mock(PromptBuilder.class), null));
  }

  @Test
  void constructor_threeArg_nullFallback_throws() {
    assertThrows(
        NullPointerException.class,
        () ->
            new LLMDecisionEngine(
                mock(PromptBuilder.class), mock(LLMClient.class), null));
  }

  @Test
  void decideAction_ParseYieldsNull_UsesAllCallHeuristic() throws LLMException {
    PromptBuilder pb = mock(PromptBuilder.class);
    LLMClient client = mock(LLMClient.class);
    when(pb.buildSystemMessage()).thenReturn(null);
    when(pb.buildPrompt(any(), any(), any())).thenReturn("u");
    when(pb.parseResponse(any(), any())).thenReturn(null);
    when(client.complete(any())).thenReturn("???");

    LLMDecisionEngine engine = new LLMDecisionEngine(pb, client, new AlwaysCallEngine());
    AIDecisionResult r = engine.decideAction(ctx, log, List.of("fold", "call"));
    assertEquals("call", r.action());
    verify(client).complete(eq("u"));
  }

  @Test
  void decideAction_ParseYieldsNull_prefersCheckWhenCallAbsent() throws LLMException {
    PromptBuilder pb = mock(PromptBuilder.class);
    LLMClient client = mock(LLMClient.class);
    when(pb.buildSystemMessage()).thenReturn(null);
    when(pb.buildPrompt(any(), any(), any())).thenReturn("u");
    when(pb.parseResponse(any(), any())).thenReturn(null);
    when(client.complete(any())).thenReturn("???");

    LLMDecisionEngine engine = new LLMDecisionEngine(pb, client, new AlwaysCallEngine());
    AIDecisionResult r = engine.decideAction(ctx, log, List.of("check", "fold"));
    assertEquals("check", r.action());
  }

  @Test
  void decideAction_ParseYieldsNull_prefersDrawCardWhenPresent() throws LLMException {
    PromptBuilder pb = mock(PromptBuilder.class);
    LLMClient client = mock(LLMClient.class);
    when(pb.buildSystemMessage()).thenReturn(null);
    when(pb.buildPrompt(any(), any(), any())).thenReturn("u");
    when(pb.parseResponse(any(), any())).thenReturn(null);
    when(client.complete(any())).thenReturn("???");

    LLMDecisionEngine engine = new LLMDecisionEngine(pb, client, new AlwaysCallEngine());
    AIDecisionResult r = engine.decideAction(ctx, log, List.of("playCard", "drawCard"));
    assertEquals("drawCard", r.action());
  }

  @Test
  void decideAction_ParseYieldsNull_withoutCallCheckDraw_usesFirstLegal() throws LLMException {
    PromptBuilder pb = mock(PromptBuilder.class);
    LLMClient client = mock(LLMClient.class);
    when(pb.buildSystemMessage()).thenReturn(null);
    when(pb.buildPrompt(any(), any(), any())).thenReturn("u");
    when(pb.parseResponse(any(), any())).thenReturn(null);
    when(client.complete(any())).thenReturn("???");

    LLMDecisionEngine engine = new LLMDecisionEngine(pb, client, new AlwaysCallEngine());
    AIDecisionResult r = engine.decideAction(ctx, log, List.of("allIn", "fold"));
    assertEquals("allIn", r.action());
  }

  private static final class MinimalGameContext implements GameContext {
    @Override
    public String gameType() {
      return "g";
    }

    @Override
    public String activePlayerId() {
      return "ai1";
    }

    @Override
    public String currentPhase() {
      return "preFlop";
    }

    @Override
    public List<String> allPlayerIds() {
      return List.of("ai1");
    }

    @Override
    public Map<String, Integer> playerBalances() {
      return Map.of("ai1", 500);
    }

    @Override
    public String toPromptFragment() {
      return "frag";
    }
  }
}
