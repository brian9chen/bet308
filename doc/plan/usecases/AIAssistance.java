package oogasalad.usecases;

// ============================================================
// USE CASE FILE: AI Assistance & Smart Features (LLM Teammate Larry)
// Covers: UC-49 (Suggest Optimal Move), UC-50 (Explain a Rule On Demand),
//         UC-51 (Generate a Custom Rule Variant), UC-52 (Summarize Session Performance),
//         UC-53 (Generate a New Card Game Specification), UC-54 (Detect Unusual Play Patterns)
//
// APIs used:
//   - oogasalad.api.model       (GameState, PlayerState, HandState, CardInstance,
//                                 RoundHistoryEntry, OutcomeType)
//   - oogasalad.api.rules       (GameRules, RulesConfig)
//   - oogasalad.api.plugin      (GamePlugin, PluginContext, EventBus, GameEvent,
//                                 EventSubscription)
//   - oogasalad.api.persistence (RulesDocumentProvider)
//
// External dependency: Anthropic Claude API (HTTP, called from a background thread)
// ============================================================

import oogasalad.api.model.*;
import oogasalad.api.persistence.*;
import oogasalad.api.plugin.*;
import oogasalad.api.rules.*;

import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * AIAssistanceUseCase demonstrates how the LLM teammate integrates with the framework
 * via the EventBus and GamePlugin interfaces, without coupling the core engine to any AI library.
 *
 * All LLM calls are asynchronous so the game loop is never blocked.
 * In the real project each feature is a separate plugin class; they are combined
 * here for documentation clarity.
 */
public class UC_AIAssistance_LLMTeammateLarry {

    // ================================================================
    // Shared LLM client helper
    // ================================================================

    /**
     * Thin wrapper around an LLM API call.
     * The real implementation uses the Anthropic Java SDK or a simple HttpClient.
     * Kept as a simple inner class here so the use cases are self-contained.
     */
    static class LLMClient {
        private final HttpClient http = HttpClient.newHttpClient();
        private static final String API_URL = "https://api.anthropic.com/v1/messages";

        /**
         * Sends a prompt asynchronously and delivers the response text to onResult.
         * onError is called if the HTTP call fails or times out.
         */
        CompletableFuture<String> ask(String prompt) {
            // Abbreviated; real impl builds proper JSON body with model/max_tokens.
            String body = """
                    {"model":"claude-opus-4-20250514","max_tokens":256,
                     "messages":[{"role":"user","content":"%s"}]}
                    """.formatted(prompt.replace("\"", "\\\""));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(API_URL))
                    .header("Content-Type", "application/json")
                    .header("x-api-key", System.getenv("ANTHROPIC_API_KEY"))
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();

            return http.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                    .thenApply(HttpResponse::body)
                    .thenApply(this::extractText);
        }

        /** Parses the text content from the Anthropic response JSON (simplified). */
        private String extractText(String json) {
            // Real impl uses a JSON library; simplified regex-style extraction here.
            int start = json.indexOf("\"text\":\"") + 8;
            int end   = json.indexOf("\"", start);
            return (start > 7 && end > start) ? json.substring(start, end) : json;
        }
    }

    private final LLMClient llm = new LLMClient();

    // ================================================================
    // UC-49 – Suggest Optimal Move
    // ================================================================

    /**
     * Called when the player clicks "Hint."
     *
     * Collaboration chain:
     *   GameState           → extract player hand value and dealer upcard attribute
     *   LLMClient.ask()     → async call with basic-strategy prompt
     *   Consumer<String>    → callback updates the JavaFX tooltip label
     *
     * UC-49: Response appears within 2 seconds (Anthropic p50 latency).
     *        If the LLM times out, show "No hint available."
     */
    public void suggestOptimalMove(
            GameState state,
            String playerId,
            Consumer<String> onSuggestion
    ) {
        PlayerState player = state.findPlayer(playerId).orElseThrow();
        int playerHandValue = player.hands().stream()
                .findFirst()
                .map(HandState::handValue)
                .orElse(0);

        // Dealer upcard: first face-up card in the dealer hand zone.
        String dealerZone = state.dealerHandZoneName();
        int dealerUpcard = state.findZone(dealerZone)
                .map(z -> z.cards().stream()
                        .filter(CardInstance::faceUp)
                        .findFirst()
                        .map(c -> (int) c.attributes().getOrDefault("blackjackValue", 0))
                        .orElse(0))
                .orElse(0);

        // UC-49: Build a concise basic-strategy prompt.
        String prompt = String.format(
                "You are a Blackjack advisor. The player's hand total is %d. " +
                "The dealer's upcard value is %d. " +
                "Recommend exactly one action from: Hit, Stand, Double Down, Split. " +
                "Reply in one sentence.",
                playerHandValue, dealerUpcard
        );

        // UC-49: Async so the game loop is not blocked.
        llm.ask(prompt)
           .thenAccept(onSuggestion)
           .exceptionally(ex -> { onSuggestion.accept("No hint available."); return null; });
    }

    // ================================================================
    // UC-50 – Explain a Rule On Demand
    // ================================================================

    /**
     * Called when the user right-clicks an action button and selects "Explain this."
     *
     * Collaboration chain:
     *   actionName (string from button)  → inserted into a short prompt
     *   LLMClient.ask()                  → async call
     *   Consumer<String> onExplanation   → popover text updated in JavaFX
     *
     * UC-50: No game state is modified. The prompt is stateless.
     */
    public void explainRule(String actionName, Consumer<String> onExplanation) {
        String prompt = String.format(
                "Explain the Blackjack rule for '%s' in exactly 2 sentences. " +
                "Use plain English for a beginner.", actionName
        );

        llm.ask(prompt)
           .thenAccept(onExplanation)
           .exceptionally(ex -> { onExplanation.accept("Explanation unavailable."); return null; });
    }

    // ================================================================
    // UC-51 – Generate a Custom Rule Variant
    // ================================================================

    /**
     * Called when the user submits a free-text house rule description.
     *
     * Collaboration chain:
     *   LLMClient.ask()          → parses natural language → JSON patch
     *   JSON patch validation     → checks keys against known rulesConfig keys
     *   GameRules / RulesConfig   → patch is applied via rulesConfig parameter map
     *
     * UC-51: The LLM returns a JSON object like {"dealerHitsSoft17": true}.
     *         We validate keys against an allowlist before applying.
     */
    public void generateRuleVariant(
            String userDescription,
            Map<String, Object> mutableRulesConfig,
            Consumer<String> onFeedback
    ) {
        String prompt = String.format(
                "The user describes a Blackjack house rule: \"%s\". " +
                "Return ONLY a valid JSON object (no prose, no markdown) mapping " +
                "one or more of these exact keys to their new values: " +
                "dealerHitsSoft17 (boolean), deckCount (integer 1-8), " +
                "blackjackPayout (number, e.g. 1.5), tableMinBet (integer). " +
                "Example: {\"dealerHitsSoft17\": true}",
                userDescription
        );

        // UC-51: Allowed config keys (security: do not deserialize arbitrary keys).
        Set<String> allowlist = Set.of("dealerHitsSoft17", "deckCount", "blackjackPayout", "tableMinBet");

        llm.ask(prompt).thenAccept(json -> {
            // Parse the JSON patch (simplified; real impl uses Jackson or Gson).
            Map<String, Object> patch = parseJsonPatch(json);
            if (patch.isEmpty()) {
                onFeedback.accept("Could not parse rule variant from description.");
                return;
            }

            // UC-51: Validate and apply only allowed keys.
            int applied = 0;
            for (Map.Entry<String, Object> entry : patch.entrySet()) {
                if (allowlist.contains(entry.getKey())) {
                    mutableRulesConfig.put(entry.getKey(), entry.getValue());
                    applied++;
                }
            }
            onFeedback.accept("Applied " + applied + " rule change(s): " + patch);
        }).exceptionally(ex -> { onFeedback.accept("Rule generation failed."); return null; });
    }

    // ================================================================
    // UC-52 – Summarize Session Performance
    // ================================================================

    /**
     * Called when the user clicks "Recap" at the end of a session.
     *
     * Collaboration chain:
     *   GameState.roundHistory()   → serialize to JSON for the prompt
     *   LLMClient.ask()            → plain-English performance summary
     *   Consumer<String>           → Stats panel text updated in JavaFX
     */
    public void summarizePerformance(GameState state, Consumer<String> onSummary) {
        List<RoundHistoryEntry> history = state.roundHistory();

        // UC-52: Build a compact summary string to keep the prompt short.
        StringBuilder sb = new StringBuilder("[");
        for (RoundHistoryEntry e : history) {
            sb.append(String.format(
                    "{round:%d,outcome:%s,bet:%d,delta:%d},",
                    e.roundNumber(), e.outcome().name(), e.betAmount(), e.netChipDelta()
            ));
        }
        if (sb.charAt(sb.length() - 1) == ',') sb.setLength(sb.length() - 1);
        sb.append("]");

        String prompt =
                "You are analyzing a Blackjack session. Here is the round history as JSON: " +
                sb + ". " +
                "In 2-3 sentences, identify any notable performance trends (e.g., consistent " +
                "losses on double-downs, good win rate against low dealer upcards). " +
                "Be specific and constructive.";

        llm.ask(prompt)
           .thenAccept(onSummary)
           .exceptionally(ex -> { onSummary.accept("Summary unavailable."); return null; });
    }

    // ================================================================
    // UC-53 – Generate a New Card Game Specification (developer tool)
    // ================================================================

    /**
     * Called from the "Game Generator" dev tool.
     *
     * Collaboration chain:
     *   LLMClient.ask()          → returns skeleton GameRules Java class stub
     *   Consumer<String>         → rendered in a code-editor pane for the developer
     *
     * UC-53: The returned string is Java source code with method stubs and Javadoc.
     *         The developer copies it into the project; no automatic compilation occurs.
     */
    public void generateGameSpecSkeleton(
            String naturalLanguageDescription,
            Consumer<String> onCodeGenerated
    ) {
        String prompt = String.format(
                "You are a Java architect. Generate a skeleton Java class called " +
                "GeneratedGameRules that implements the following interface:\n\n" +
                "interface GameRules {\n" +
                "    String gameId();\n" +
                "    void setupDeck(RulesSetupContext ctx) throws RulesSetupException;\n" +
                "    ValidationResult validateAction(GameAction action, String playerId, GameState state);\n" +
                "    void applyAction(GameAction action, String playerId, GameState state);\n" +
                "    void resolveRound(GameState state);\n" +
                "}\n\n" +
                "The game is described as: \"%s\".\n" +
                "Include Javadoc comments on each method explaining the game-specific logic. " +
                "Use TODO comments for placeholder logic. Return ONLY the Java code.",
                naturalLanguageDescription
        );

        llm.ask(prompt)
           .thenAccept(onCodeGenerated)
           .exceptionally(ex -> { onCodeGenerated.accept("// Code generation failed."); return null; });
    }

    // ================================================================
    // UC-54 – Detect Unusual Play Patterns (plugin)
    // ================================================================

    /**
     * LLMAnalysisPlugin listens for ROUND_ENDED events, collects the last 10 actions,
     * and asks the LLM to flag statistically unusual decisions.
     *
     * Collaboration:
     *   GamePlugin.onAttach()          → subscribes to "ROUND_ENDED"
     *   GameState.roundHistory()       → last 10 entries sent to LLM
     *   LLMClient.ask()                → async analysis
     *   EventBus "AI_PATTERN_FLAG"     → non-intrusive HUD notification
     *
     * UC-54: Toggled on/off via a settings flag in the session; plugin self-disables.
     */
    static class LLMAnalysisPlugin implements GamePlugin {

        private final LLMClient llm;
        private boolean enabled; // UC-54: can be toggled in settings

        LLMAnalysisPlugin(LLMClient llm, boolean enabled) {
            this.llm     = llm;
            this.enabled = enabled;
        }

        @Override
        public void onAttach(PluginContext context) {
            EventBus bus        = context.eventBus();
            GameSession session = context.session();

            bus.subscribe("ROUND_ENDED", event -> {
                if (!enabled) return; // UC-54: feature toggle

                GameState state = session.state();
                List<RoundHistoryEntry> last10 = getLast10(state.roundHistory());
                if (last10.isEmpty()) return;

                // Build compact action summary for LLM.
                StringBuilder sb = new StringBuilder();
                for (RoundHistoryEntry e : last10) {
                    sb.append(String.format("round=%d outcome=%s bet=%d delta=%d; ",
                            e.roundNumber(), e.outcome().name(), e.betAmount(), e.netChipDelta()));
                }

                String prompt =
                        "You are a Blackjack statistician. Analyze these recent player decisions: " +
                        sb + ". " +
                        "If you detect a statistically unusual pattern (e.g., standing on low totals, " +
                        "excessive splitting), describe it in one sentence starting with 'Notice:'. " +
                        "If nothing is unusual, reply with exactly 'OK'.";

                // UC-54: Async; game continues while LLM thinks.
                llm.ask(prompt).thenAccept(response -> {
                    if (response.startsWith("OK") || response.isBlank()) return;
                    // UC-54: Non-intrusive HUD notification via EventBus.
                    bus.publish(new GameEvent() {
                        @Override public String key() { return "AI_PATTERN_FLAG"; }
                        @Override public Map<String, Object> payload() {
                            return Map.of("message", response);
                        }
                    });
                });
            });
        }

        private List<RoundHistoryEntry> getLast10(List<RoundHistoryEntry> history) {
            int from = Math.max(0, history.size() - 10);
            return history.subList(from, history.size());
        }

        public void setEnabled(boolean enabled) { this.enabled = enabled; }
    }

    // ================================================================
    // Private helpers
    // ================================================================

    /** Very simplified JSON patch parser (real impl uses Gson/Jackson). */
    private Map<String, Object> parseJsonPatch(String json) {
        Map<String, Object> result = new LinkedHashMap<>();
        // Example input: {"dealerHitsSoft17": true, "deckCount": 4}
        json = json.trim().replaceAll("[{}]", "");
        for (String pair : json.split(",")) {
            String[] kv = pair.split(":", 2);
            if (kv.length != 2) continue;
            String key = kv[0].trim().replaceAll("\"", "");
            String val = kv[1].trim();
            // Detect booleans and integers.
            if ("true".equals(val))       result.put(key, true);
            else if ("false".equals(val)) result.put(key, false);
            else {
                try { result.put(key, Integer.parseInt(val)); }
                catch (NumberFormatException e) {
                    try { result.put(key, Double.parseDouble(val)); }
                    catch (NumberFormatException e2) { result.put(key, val.replaceAll("\"", "")); }
                }
            }
        }
        return result;
    }

    // Placeholder to satisfy compiler (GameSession not imported at class level).
    interface GameSession {
        GameState state();
        GamePhase phase();
        oogasalad.api.engine.ActionProcessingResult processAction(GameAction action);
        void resetRound();
        void replaceState(GameState s);
    }
}
