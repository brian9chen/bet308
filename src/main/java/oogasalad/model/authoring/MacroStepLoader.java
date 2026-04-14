package oogasalad.model.authoring;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads a JSON array of {@link Step} from a classpath resource. Used for authoring macros that
 * expand to normal step lists (same shape as {@code phases.*.steps} in a game file).
 */
public final class MacroStepLoader {

  /** Steps from {@code data/games/blackjack.json} phase {@code setup} (buildDeck + shuffle). */
  public static final String BLACKJACK_SETUP_DRAWPILE = "/macros/blackjack_setup_drawpile.json";

  private static final Gson GSON =
      new GsonBuilder().registerTypeAdapter(Step.class, new StepDeserializer()).create();

  private static final Type STEP_LIST_TYPE = new TypeToken<List<Step>>() {}.getType();

  private MacroStepLoader() {}

  /**
   * Loads steps from a resource path such as {@code "/macros/blackjack_setup_drawpile.json"}.
   *
   * @return a mutable list of new {@link Step} instances
   */
  public static List<Step> load(String classpathResource) throws IOException {
    try (InputStream in = MacroStepLoader.class.getResourceAsStream(classpathResource)) {
      if (in == null) {
        throw new IOException("Classpath resource not found: " + classpathResource);
      }
      try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
        List<Step> parsed = GSON.fromJson(reader, STEP_LIST_TYPE);
        if (parsed == null) {
          return new ArrayList<>();
        }
        return new ArrayList<>(parsed);
      }
    }
  }
}
