package oogasalad.model.authoring.llm;

import static oogasalad.model.config.GameValidator.hasErrors;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import oogasalad.model.ai.llm.LLMClient;
import oogasalad.model.ai.llm.LLMClient.LLMException;
import oogasalad.model.ai.llm.LLMOptions;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.model.config.GameValidator;
import oogasalad.util.ResourcePaths;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Exercises {@link LLMAuthoringEngine#generate(AuthoringRequest, java.util.function.Consumer)} with a
 * mocked {@link LLMClient} (and a hand-written client for the streaming path) plus real file-based
 * loading of reference game JSON.
 */
@ExtendWith(MockitoExtension.class)
class LLMAuthoringEngineTest {

  private static String loadBlackjackJson() throws IOException {
    return Files.readString(
        ResourcePaths.resolveDataPrefixPath("data/games/default/blackjack.json"));
  }

  private static String blackjackWithEmptyPhaseOrder(String good) {
    JsonObject root = JsonParser.parseString(good).getAsJsonObject();
    root.add("phaseOrder", new JsonArray());
    return new Gson().toJson(root);
  }

  private static LLMAuthoringEngine engine(LLMClient client, Path draftDir, LLMOptions options) {
    return new LLMAuthoringEngine(
        client, new AuthoringPromptBuilder(null), draftDir, options);
  }

  @Test
  void constructor_nullLlmClient_throws() {
    assertThrows(
        NullPointerException.class,
        () -> new LLMAuthoringEngine(null, new AuthoringPromptBuilder(null), Path.of("d"), null));
  }

  @Test
  void constructor_nullPromptBuilder_throws() {
    assertThrows(
        NullPointerException.class,
        () -> new LLMAuthoringEngine(mock(LLMClient.class), null, Path.of("d"), null));
  }

  @Test
  void constructor_nullDraftDirectory_throws() {
    assertThrows(
        NullPointerException.class,
        () ->
            new LLMAuthoringEngine(
                mock(LLMClient.class), new AuthoringPromptBuilder(null), null, null));
  }

  @Test
  void constructor_nullOptions_usesDefaults() {
    assertDoesNotThrow(
        () ->
            new LLMAuthoringEngine(
                mock(LLMClient.class), new AuthoringPromptBuilder(null), Path.of("d"), null));
  }

  @Test
  void generate_nullRequest_throws() {
    LLMClient c = mock(LLMClient.class);
    LLMAuthoringEngine eng = engine(c, Path.of("d"), LLMOptions.defaults());
    assertThrows(NullPointerException.class, () -> eng.generate(null));
    assertThrows(NullPointerException.class, () -> eng.generate(null, s -> {}));
  }

  @Test
  void complete_throwsLlmException_wrapsAsAuthoringException(@TempDir Path draftDir)
      throws Exception {
    LLMClient c = mock(LLMClient.class);
    doThrow(new LLMException("api down")).when(c).complete(any(), any(), any());
    LLMAuthoringEngine eng = engine(c, draftDir, LLMOptions.defaults());
    LLMAuthoringException ex =
        assertThrows(
            LLMAuthoringException.class,
            () -> eng.generate(AuthoringRequest.fromScratch("a trick-taking game")));
    assertTrue(ex.getMessage().contains("LLM request failed"));
    assertNotNull(ex.getCause());
  }

  @Test
  void responseWithoutJsonObject_throws(@TempDir Path draftDir) throws Exception {
    LLMClient c = mock(LLMClient.class);
    doReturn("no json object in here { ").when(c).complete(any(), any(), any());
    LLMAuthoringEngine eng = engine(c, draftDir, LLMOptions.defaults());
    assertThrows(
        LLMAuthoringException.class, () -> eng.generate(AuthoringRequest.fromScratch("a game")));
  }

  @Test
  void generate_validJsonFirstTry_returnsDefinitionAndWroteDraft(@TempDir Path draftDir)
      throws Exception {
    String json = loadBlackjackJson();
    LLMClient c = mock(LLMClient.class);
    doReturn(json).when(c).complete(any(), any(), any());
    LLMAuthoringEngine eng = engine(c, draftDir, LLMOptions.defaults());
    AuthoringResult r = eng.generate(AuthoringRequest.fromScratch("a blackjack-like game"));
    assertNotNull(r.definition());
    assertNotNull(r.savedPath());
    assertTrue(Files.exists(r.savedPath()));
    assertFalse(hasErrors(r.validationIssues()));
  }

  @Test
  void badBlackjackWithEmptyPhaseOrder_producesValidationErrors(@TempDir Path tempDir)
      throws Exception {
    String bad = blackjackWithEmptyPhaseOrder(loadBlackjackJson());
    Path p = tempDir.resolve("bad.json");
    Files.writeString(p, bad);
    var def = new GameDefinitionLoader().load(p);
    assertTrue(hasErrors(new GameValidator().validate(def)));
  }

  @Test
  void generate_validationErrors_repairSucceeds(@TempDir Path draftDir) throws Exception {
    String good = loadBlackjackJson();
    String bad = blackjackWithEmptyPhaseOrder(good);
    LLMClient c = mock(LLMClient.class);
    doReturn(bad, good).when(c).complete(any(), any(), any());
    LLMAuthoringEngine eng = engine(c, draftDir, LLMOptions.defaults());
    AuthoringResult r = eng.generate(AuthoringRequest.fromScratch("a game"));
    assertNotNull(r.definition());
    assertFalse(hasErrors(r.validationIssues()));
    verify(c, atLeast(2)).complete(any(), any(), any());
  }

  @Test
  void generate_repairStillFailing_throwsWithDiagnostics(@TempDir Path draftDir) throws Exception {
    String bad = blackjackWithEmptyPhaseOrder(loadBlackjackJson());
    LLMClient c = mock(LLMClient.class);
    doReturn(bad, bad).when(c).complete(any(), any(), any());
    LLMAuthoringEngine eng = engine(c, draftDir, LLMOptions.defaults());
    LLMAuthoringException ex =
        assertThrows(
            LLMAuthoringException.class,
            () -> eng.generate(AuthoringRequest.fromScratch("a game")));
    assertTrue(ex.getMessage().contains("validation errors after one repair"));
  }

  @Test
  void generate_streaming_usesStreamPathAndNotifiesDeltas(@TempDir Path draftDir) throws Exception {
    String json = loadBlackjackJson();
    LLMClient c =
        new LLMClient() {
          @Override
          public String complete(String prompt) throws LLMException {
            return json;
          }

          @Override
          public String complete(String system, String user, LLMOptions options) {
            return json;
          }
        };
    LLMAuthoringEngine eng = engine(c, draftDir, LLMOptions.defaults().withStream(true));
    var chars = new java.util.concurrent.atomic.AtomicInteger();
    eng.generate(AuthoringRequest.fromScratch("a game with streaming"), s -> chars.addAndGet(s.length()));
    // Default completeStreaming in LLMClient calls complete and forwards one text delta
    assertTrue(chars.get() > 0, "onStreamDelta should receive streamed text");
  }

  @Test
  void generate_extractsJsonThatDoesNotLoad_throws(@TempDir Path draftDir) throws Exception {
    LLMClient c = mock(LLMClient.class);
    doReturn("{\"a\":1}").when(c).complete(any(), any(), any());
    LLMAuthoringEngine eng = engine(c, draftDir, LLMOptions.defaults());
    assertThrows(
        LLMAuthoringException.class, () -> eng.generate(AuthoringRequest.fromScratch("a game")));
  }
}
