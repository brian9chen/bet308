package oogasalad.model.authoring.llm;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * @author Michael Lei
 */
class AuthoringPromptBuilderTest {

  @Test
  void systemMessage_includesHardRulesAndActionCatalog() {
    AuthoringPromptBuilder builder = new AuthoringPromptBuilder(null);
    String sys = builder.systemMessage();
    assertTrue(sys.contains("single valid"), "system message should forbid extra prose");
    assertTrue(sys.contains("action"), "system message should mention step action catalog");
    assertTrue(sys.contains("\"deal\""),
        "system message should embed the action catalog (deal is a known action)");
  }

  @Test
  void systemMessage_streaming_includesThinkAndFinalJson() {
    AuthoringPromptBuilder builder = new AuthoringPromptBuilder(null);
    String sys = builder.systemMessage(true);
    assertTrue(sys.contains("THINK:"), "streaming prompt should require THINK lines");
    assertTrue(sys.contains("FINAL_JSON:"), "streaming prompt should require FINAL_JSON marker");
  }

  @Test
  void systemMessage_includesExampleWhenProvided() {
    AuthoringPromptBuilder builder =
        new AuthoringPromptBuilder("{\"meta\":{\"name\":\"SampleGame\"}}");
    assertTrue(builder.systemMessage().contains("SampleGame"));
  }

  @Test
  void userMessage_fromScratch_includesPromptText() {
    AuthoringPromptBuilder builder = new AuthoringPromptBuilder(null);
    String msg = builder.userMessage(AuthoringRequest.fromScratch("4-player trick-taking game"));
    assertTrue(msg.contains("4-player trick-taking game"));
    assertTrue(msg.contains("from scratch"));
  }

  @Test
  void userMessage_variation_embedsBaseJsonAndPrompt() {
    AuthoringPromptBuilder builder = new AuthoringPromptBuilder(null);
    String baseJson = "{\"meta\":{\"name\":\"Base\"}}";
    String msg = builder.userMessage(
        AuthoringRequest.variation("make it 6 players", baseJson));
    assertTrue(msg.contains(baseJson), "should inline the base JSON");
    assertTrue(msg.contains("make it 6 players"));
    assertTrue(msg.contains("variation"));
  }

  @Test
  void repairUserMessage_includesIssuesAndPriorJson() {
    AuthoringPromptBuilder builder = new AuthoringPromptBuilder(null);
    String msg = builder.repairUserMessage(
        "{\"bad\":true}",
        List.of("[ERROR] phaseOrder is empty", "[WARN] No zones defined"));
    assertTrue(msg.contains("phaseOrder is empty"));
    assertTrue(msg.contains("No zones defined"));
    assertTrue(msg.contains("{\"bad\":true}"));
  }
}
