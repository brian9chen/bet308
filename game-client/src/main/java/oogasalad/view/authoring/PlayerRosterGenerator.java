package oogasalad.view.authoring;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import oogasalad.model.authoring.PlayerDefinition;

/**
 * Builds static {@link PlayerDefinition} maps from authoring recipe JSON ({@code *.recipe.json})
 * and {@code kAis} (count of {@code AI_1..AI_k}). Humans are represented only by the returned
 * {@link PlayerMacroResult#playerTemplate()}.
 *
 * @author Andrew Li
 */
public final class PlayerRosterGenerator {

  private static final Gson GSON = new Gson();
  private static final String STRATEGY_PVP = "pvp";
  private static final String STRATEGY_VS_DEALER = "vsDealer";
  private static final int DEFAULT_AI_BALANCE = 1000;

  private PlayerRosterGenerator() {}

  /**
   * @param recipeJson UTF-8 recipe text (not a classpath path)
   * @param kAis number of {@code AI_1..AI_k} entries
   */
  public static PlayerMacroResult fromRecipe(String recipeJson, int kAis) throws IOException {
    JsonObject root = JsonParser.parseString(recipeJson).getAsJsonObject();
    if (!root.has("strategy")) {
      throw new IOException("Player recipe must include \"strategy\"");
    }
    String strategy = root.get("strategy").getAsString();
    int aiBalance = root.has("aiBalance") ? root.get("aiBalance").getAsInt() : DEFAULT_AI_BALANCE;
    if (!root.has("template")) {
      throw new IOException("Player recipe must include \"template\"");
    }
    PlayerDefinition template =
        GSON.fromJson(root.get("template"), PlayerDefinition.class);
    PlayerDefinition templateForLoad =
        new PlayerDefinition(
            null,
            template.role() != null ? template.role() : "Player",
            template.type() != null ? template.type() : "human",
            template.balance());

    Map<String, PlayerDefinition> players = new LinkedHashMap<>();

    switch (strategy) {
      case STRATEGY_PVP -> fillAis(players, kAis, aiBalance);
      case STRATEGY_VS_DEALER -> {
        if (!root.has("dealer")) {
          throw new IOException("vsDealer recipe must include \"dealer\"");
        }
        PlayerDefinition dealer =
            GSON.fromJson(root.get("dealer"), PlayerDefinition.class);
        players.put(dealer.id(), dealer);
        fillAis(players, kAis, aiBalance);
      }
      default -> throw new IOException("Unknown player macro strategy: " + strategy);
    }

    return new PlayerMacroResult(players, templateForLoad);
  }

  private static void fillAis(Map<String, PlayerDefinition> players, int kAis, int aiBalance)
      throws IOException {
    if (kAis < 0) {
      throw new IOException("kAis must be >= 0");
    }
    for (int i = 1; i <= kAis; i++) {
      String id = "AI_" + i;
      players.put(id, new PlayerDefinition(id, "Player", "ai", aiBalance));
    }
  }

  /** Result of expanding a player macro recipe. */
  public record PlayerMacroResult(
      Map<String, PlayerDefinition> players, PlayerDefinition playerTemplate) {}
}
