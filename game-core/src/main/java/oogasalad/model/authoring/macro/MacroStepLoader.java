package oogasalad.model.authoring.macro;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import oogasalad.model.authoring.Step;
import oogasalad.model.authoring.StepDeserializer;

/**
 * Loads a JSON array of {@link Step} from a classpath resource or raw JSON text. Used for
 * authoring macros that expand to normal step lists (same shape as {@code phases.*.steps} in a
 * game file).
 *
 * <p>Parsing errors from malformed JSON will surface as {@link com.google.gson.JsonSyntaxException}
 * (unchecked).
 *
 * @author Andrew Li
 */
public final class MacroStepLoader {

  private static final Gson GSON =
      new GsonBuilder().registerTypeAdapter(Step.class, new StepDeserializer()).create();

  private static final Type STEP_LIST_TYPE = new TypeToken<List<Step>>() {}.getType();

  private MacroStepLoader() {}

  /**
   * Loads steps from a resource path such as {@code "/macros/phases/blackjack_setup_drawpile.json"}.
   *
   * @return a mutable list of new {@link Step} instances
   */
  public static List<Step> load(String classpathResource) throws IOException {
    try (InputStream in = MacroStepLoader.class.getResourceAsStream(classpathResource)) {
      if (in == null) {
        throw new IOException("Classpath resource not found: " + classpathResource);
      }
      try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
        return parseStepList(reader);
      }
    }
  }

  /** Reads the raw UTF-8 text of a classpath resource (e.g. before placeholder substitution). */
  public static String readClasspathText(String classpathResource) throws IOException {
    try (InputStream in = MacroStepLoader.class.getResourceAsStream(classpathResource)) {
      if (in == null) {
        throw new IOException("Classpath resource not found: " + classpathResource);
      }
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  /**
   * Parses a JSON array of steps after template substitution (same format as {@link #load}).
   */
  public static List<Step> loadStepsFromJson(String jsonArray) throws IOException {
    try (Reader reader = new StringReader(jsonArray)) {
      return parseStepList(reader);
    }
  }

  private static List<Step> parseStepList(Reader reader) {
    List<Step> parsed = GSON.fromJson(reader, STEP_LIST_TYPE);
    if (parsed == null) {
      return new ArrayList<>();
    }
    return new ArrayList<>(parsed);
  }
}
