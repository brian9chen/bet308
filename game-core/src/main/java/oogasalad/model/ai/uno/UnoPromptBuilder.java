package oogasalad.model.ai.uno;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.ActionEntry;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.llm.PromptBuilder;
import oogasalad.model.ai.uno.UnoGameContext.PlayableCard;

/**
 * Builds a structured natural-language prompt for an LLM to play UNO. Encodes the AI's hand,
 * playable cards with their instance IDs, the discard pile state, and legal actions into a format
 * that guides the model toward outputting a single parseable action.
 *
 * @author Brian Chen
 */
public class UnoPromptBuilder implements PromptBuilder {

  private static final String SYSTEM_PREAMBLE = """
      You are an expert UNO AI. You must analyze the game state and choose the single best action.

      ## Decision Framework

      1. **Matching Priority**: Play a card that matches the current active color or the top \
      discard rank. Prefer playing cards that change the game in your favor.

      2. **Action Cards**: Skip, Reverse, and DrawTwo are powerful — use them strategically:
         - Play DrawTwo / Skip when the next player has few cards
         - Reverse when direction change benefits you
         - Save action cards to disrupt opponents close to winning

      3. **Wild Cards**: Save Wild and WildDrawFour for when you have no other legal play, or \
      when you need to switch to a color you hold many of.
         - WildDrawFour is the strongest card — use it to punish players with few cards

      4. **Color Choice**: When playing a Wild, choose the color you have the most of in hand.

      5. **Hand Management**: Try to reduce hand size. If an opponent has 1-2 cards, play \
      aggressively with action cards to slow them down.

      6. **Drawing**: Only draw if you have no playable cards, or if drawing is strategically \
      better than playing a weak card.

      ## Response Format

      You MUST respond with EXACTLY ONE action:
      - To play a card: "playCard <instanceId>" where <instanceId> is the card's ID shown in brackets
      - To draw a card: "drawCard"
      - To choose a color: "chooseColor <color>" where <color> is Red, Yellow, Green, or Blue
      - Do NOT include any explanation, reasoning, or extra text. Just the action.""";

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
      appendActionHistory(prompt, context, actionLog);
      prompt.append("\n");
    }

    prompt.append("=== YOUR LEGAL ACTIONS ===\n");
    prompt.append(String.join(", ", legalActions));
    prompt.append("\n\n");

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

    prompt.append("What is your action?");
    if (legalActions.contains("playCard")) {
      prompt.append(" (if playCard, include the card ID like 'playCard card_42')");
    }
    if (legalActions.contains("chooseColor")) {
      prompt.append(" (respond with 'chooseColor <color>')");
    }
    prompt.append(":");

    return prompt.toString();
  }

  @Override
  public AIDecisionResult parseResponse(String response, List<String> legalActions) {
    if (response == null || response.isBlank()) {
      return fallbackResult(legalActions);
    }
    String cleaned = response.trim();
    String lower = cleaned.toLowerCase();

    if (legalActions.contains("playCard") && lower.startsWith("playcard")) {
      String cardId = extractToken(cleaned, "playCard");
      if (cardId == null) {
        cardId = extractToken(cleaned, "playcard");
      }
      if (cardId != null && !cardId.isEmpty()) {
        return AIDecisionResult.withData("playCard", Map.of("cardId", cardId));
      }
    }

    if (legalActions.contains("chooseColor") && lower.startsWith("choosecolor")) {
      String color = extractToken(cleaned, "chooseColor");
      if (color == null) {
        color = extractToken(cleaned, "choosecolor");
      }
      if (color != null && !color.isEmpty()) {
        String normalized = normalizeColor(color);
        if (normalized != null) {
          return AIDecisionResult.withData("chooseColor", Map.of("chosenColor", normalized));
        }
      }
    }

    if (legalActions.contains("drawCard") && lower.contains("drawcard")) {
      return AIDecisionResult.of("drawCard");
    }

    for (String legal : legalActions) {
      if (lower.contains(legal.toLowerCase())) {
        return AIDecisionResult.of(legal);
      }
    }

    return fallbackResult(legalActions);
  }

  private AIDecisionResult fallbackResult(List<String> legalActions) {
    if (legalActions.contains("drawCard")) {
      return AIDecisionResult.of("drawCard");
    }
    return AIDecisionResult.of(legalActions.getFirst());
  }

  private String extractToken(String text, String prefix) {
    int idx = text.indexOf(prefix);
    if (idx < 0) {
      idx = text.toLowerCase().indexOf(prefix.toLowerCase());
    }
    if (idx < 0) {
      return null;
    }
    String after = text.substring(idx + prefix.length()).trim();
    int space = after.indexOf(' ');
    return space > 0 ? after.substring(0, space).trim() : after.trim();
  }

  private String normalizeColor(String raw) {
    String lower = raw.toLowerCase().trim();
    return switch (lower) {
      case "red" -> "Red";
      case "yellow" -> "Yellow";
      case "green" -> "Green";
      case "blue" -> "Blue";
      default -> null;
    };
  }

  private void appendActionHistory(StringBuilder sb, GameContext context, HandActionLog log) {
    for (ActionEntry entry : log.entries()) {
      String actor = context.actionHistoryActorLabel(entry.playerId());
      sb.append("  ").append(actor).append(" ").append(entry.action());
      if (entry.amount().isPresent()) {
        sb.append(" ").append(entry.amount().getAsInt());
      }
      sb.append("\n");
    }
  }
}
