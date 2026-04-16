package oogasalad.model.advice.uno;

import java.util.List;
import java.util.Objects;
import oogasalad.model.advice.LLMAdviceEngine.AdvicePromptBuilder;
import oogasalad.model.ai.ActionEntry;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.uno.UnoGameContext;
import oogasalad.model.ai.uno.UnoGameContext.PlayableCard;

/**
 * Builds an UNO-specific advice prompt for human players. The prompt asks the LLM to return
 * strict JSON so downstream parsing in {@code LLMAdviceEngine} remains deterministic.
 *
 * @author Brian Chen
 */
public class UnoAdvicePromptBuilder implements AdvicePromptBuilder {

  private static final String SYSTEM_PREAMBLE = """
      You are an expert UNO coach helping a human player choose their next action.
      Use only the provided game state and legal actions.

      You MUST return valid JSON with this exact shape:
      {
        "suggestedAction": "<one legal action exactly as listed>",
        "cardId": "<card instance id, only when suggestedAction is playCard, otherwise omit>",
        "chosenColor": "<Red|Yellow|Green|Blue, only when suggestedAction is chooseColor, otherwise omit>",
        "rationale": "<1-3 concise sentences>",
        "confidence": "<high|medium|low>"
      }

      Rules:
      - suggestedAction must be one of the legal actions exactly.
      - Do not include markdown, code fences, or extra keys.
      - If action is "playCard", you must include cardId with the instance ID of the card.
      - If action is "chooseColor", you must include chosenColor.
      - Keep rationale concise and practical for a human decision.""";

  @Override
  public String buildSystemMessage() {
    return SYSTEM_PREAMBLE;
  }

  @Override
  public String buildPrompt(
      GameContext context, HandActionLog actionLog, List<String> legalActions) {
    Objects.requireNonNull(context, "context");
    Objects.requireNonNull(legalActions, "legalActions");

    StringBuilder prompt = new StringBuilder();
    prompt.append("=== GAME STATE ===\n");
    prompt.append(context.toPromptFragment()).append("\n");

    if (actionLog != null && !actionLog.isEmpty()) {
      prompt.append("=== ROUND ACTION HISTORY ===\n");
      for (ActionEntry entry : actionLog.entries()) {
        String actor = context.actionHistoryActorLabel(entry.playerId());
        prompt.append("  ").append(actor).append(" ").append(entry.action());
        if (entry.amount().isPresent()) {
          prompt.append(" ").append(entry.amount().getAsInt());
        }
        prompt.append("\n");
      }
      prompt.append("\n");
    }

    prompt.append("=== YOUR LEGAL ACTIONS ===\n");
    prompt.append(String.join(", ", legalActions)).append("\n\n");

    if (legalActions.contains("playCard") && context instanceof UnoGameContext uno) {
      prompt.append("=== PLAYABLE CARDS ===\n");
      for (PlayableCard c : uno.playableCards()) {
        String display = "Wild".equalsIgnoreCase(c.suit()) ? c.rank() : c.suit() + " " + c.rank();
        prompt.append("  ").append(display).append(" [").append(c.instanceId()).append("]\n");
      }
      prompt.append("\n");
    }

    if (legalActions.contains("chooseColor")) {
      prompt.append("=== AVAILABLE COLORS ===\n");
      prompt.append("Red, Yellow, Green, Blue\n\n");
    }

    prompt.append("Provide the best recommendation now in valid JSON only.");
    return prompt.toString();
  }
}
