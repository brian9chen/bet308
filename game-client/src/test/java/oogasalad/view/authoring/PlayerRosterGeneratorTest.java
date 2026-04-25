package oogasalad.view.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import oogasalad.model.authoring.PlayerDefinition;
import org.junit.jupiter.api.Test;

class PlayerRosterGeneratorTest {

  @Test
  void fromRecipe_pvpWithThreeRosterSlots_generatesOnlyAisWithHumanTemplate() throws IOException {
    String recipe =
        new String(
            getClass()
                .getResourceAsStream("/macros/players/pvp_players.recipe.json")
                .readAllBytes(),
            StandardCharsets.UTF_8);
    PlayerRosterGenerator.PlayerMacroResult r = PlayerRosterGenerator.fromRecipe(recipe, 3);
    assertEquals(3, r.players().size());
    assertTrue(r.players().containsKey("AI_1"));
    assertTrue(r.players().containsKey("AI_3"));
    assertFalse(r.players().containsKey("Human_1"));
    assertEquals("ai", r.players().get("AI_2").type());
    PlayerDefinition t = r.playerTemplate();
    assertEquals("human", t.type());
    assertNull(t.id(), "template player should have no ID");
  }

  @Test
  void fromRecipe_vsDealerOneOpponent_includesDealerAndAi() throws IOException {
    String recipe =
        new String(
            getClass()
                .getResourceAsStream("/macros/players/vs_dealer_players.recipe.json")
                .readAllBytes(),
            StandardCharsets.UTF_8);
    PlayerRosterGenerator.PlayerMacroResult r = PlayerRosterGenerator.fromRecipe(recipe, 1);
    assertEquals(2, r.players().size());
    assertEquals("Dealer", r.players().get("dealer").role());
    assertTrue(r.players().containsKey("AI_1"));
    assertFalse(r.players().containsKey("Human_1"));
  }

  @Test
  void fromRecipe_missingStrategy_throwsIOException() {
    String recipe = """
        { "template": { "role": "Player", "type": "human", "balance": 1000 } }
        """;
    assertThrows(IOException.class, () -> PlayerRosterGenerator.fromRecipe(recipe, 1));
  }

  @Test
  void fromRecipe_unknownStrategy_throwsIOException() {
    String recipe = """
        {
          "strategy": "mystery",
          "template": { "role": "Player", "type": "human", "balance": 1000 }
        }
        """;
    assertThrows(IOException.class, () -> PlayerRosterGenerator.fromRecipe(recipe, 1));
  }

  @Test
  void fromRecipe_vsDealerMissingDealer_throwsIOException() {
    String recipe = """
        {
          "strategy": "vsDealer",
          "template": { "role": "Player", "type": "human", "balance": 1000 }
        }
        """;
    assertThrows(IOException.class, () -> PlayerRosterGenerator.fromRecipe(recipe, 1));
  }

  @Test
  void fromRecipe_negativeKAis_throwsIOException() {
    String recipe = """
        {
          "strategy": "pvp",
          "template": { "role": "Player", "type": "human", "balance": 1000 }
        }
        """;
    assertThrows(IOException.class, () -> PlayerRosterGenerator.fromRecipe(recipe, -1));
  }

  @Test
  void fromRecipe_templateMissingRoleAndType_defaultsToPlayerHuman() throws IOException {
    String recipe = """
        {
          "strategy": "pvp",
          "template": { "balance": 123 }
        }
        """;
    PlayerRosterGenerator.PlayerMacroResult r = PlayerRosterGenerator.fromRecipe(recipe, 0);
    PlayerDefinition t = r.playerTemplate();
    assertEquals("Player", t.role());
    assertEquals("human", t.type());
  }
}
