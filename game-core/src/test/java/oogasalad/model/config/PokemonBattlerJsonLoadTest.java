package oogasalad.model.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.profile.AiProfile;
import oogasalad.model.authoring.profile.EngineProfile;
import oogasalad.model.authoring.profile.TableLayout;
import org.junit.jupiter.api.Test;

/**
 * Smoke test that the authored {@code pokemon_battler.json} parses cleanly through the standard
 * {@link GameDefinitionLoader}. Catches: missing required fields, mismatched profile ids, and
 * malformed cardType records.
 *
 * @author Michael Lei
 */
class PokemonBattlerJsonLoadTest {

  private static final Path JSON_PATH = Paths.get(System.getProperty("user.dir"))
      .resolve("../game-client/data/games/pokemon_battler.json")
      .normalize();

  @Test
  void load_PokemonBattler_ParsesAllRequiredSections() throws IOException {
    if (!Files.exists(JSON_PATH)) {
      return;
    }
    GameDefinition def = new GameDefinitionLoader().load(JSON_PATH);

    assertNotNull(def.meta());
    assertEquals("Pokémon Battler", def.meta().name());
    assertEquals(EngineProfile.POKEMON, def.meta().engineProfile());
    assertEquals(AiProfile.POKEMON, def.meta().aiProfile());
    assertEquals(TableLayout.BATTLE_GRID, def.meta().tableLayout());

    assertEquals(12, def.cardTypes().size(), "expected 12 Pokémon types");
    CardTemplate charmander = def.cardTypes().get("charmander");
    assertNotNull(charmander);
    assertEquals(200, charmander.values().getFirst());
    assertTrue(charmander.tags().stream().anyMatch(t -> t.startsWith("move:Scratch")));

    assertNotNull(def.zones().get("active"));
    assertNotNull(def.zones().get("bench"));
    assertNotNull(def.zones().get("fainted"));
    assertTrue(def.zones().get("active").perPlayer());

    assertEquals(
        List.of("setup", "dealTeams", "initBattle", "playRound", "resolution", "cleanup"),
        def.phaseOrder());
    assertFalse(def.phases().isEmpty());
    assertNotNull(def.phases().get("playRound"));
  }

  @Test
  void load_PokemonBattler_AllPokemonHaveTwoMoves() throws IOException {
    if (!Files.exists(JSON_PATH)) {
      return;
    }
    GameDefinition def = new GameDefinitionLoader().load(JSON_PATH);
    for (CardTemplate t : def.cardTypes().values()) {
      long moveCount = t.tags().stream().filter(tag -> tag.startsWith("move:")).count();
      assertEquals(2, moveCount, "card " + t.id() + " should have exactly 2 move tags");
    }
  }
}
