package oogasalad.model.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.model.interpreter.GameflowInterpreter;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.util.ResourcePaths;
import org.junit.jupiter.api.Test;

/**
 * Loads and smoke-tests {@code data/games/default/exploding_kittens_minimal.json}: UNO-deck
 * minimal exploding-kitten rules, validation, and a few turn-flow invariants (forced draw vs Skip).
 */
class ExplodingKittensMinimalGameTest {

  private static final Path EK_MINIMAL =
      ResourcePaths.resolveDataPrefixPath("data/games/default/exploding_kittens_minimal.json");

  private static final Set<String> NUMERIC_RANKS =
      Set.of("0", "1", "2", "3", "4", "5", "6", "7", "8", "9");

  private final GameDefinitionLoader loader = new GameDefinitionLoader();

  @Test
  void explodingKittensMinimalJson_resolvesUnderDataRoot() {
    assertTrue(
        Files.exists(EK_MINIMAL),
        "Expected game file at " + EK_MINIMAL.toAbsolutePath());
  }

  @Test
  void gameDefinitionLoader_loadsExplodingKittensMinimal() throws IOException {
    GameDefinition def = loader.load(EK_MINIMAL);
    assertNotNull(def.meta());
    assertTrue(def.meta().name().contains("Exploding Kittens"));
    assertEquals("data/cards/uno_cards.json", def.deckSource());
    assertTrue(def.decks().containsKey("unoDeck"));
    assertFalse(def.cardEffects().containsKey("Skip"),
        "Skip must not use skipNext — Skip only ends turn without drawing");
    assertTrue(def.cardEffects().containsKey("DrawTwo"));
    assertFalse(def.cardEffects().containsKey("Wild"));
    assertFalse(def.cardEffects().containsKey("WildDrawFour"));
  }

  @Test
  void gameValidator_loadedExplodingKittensMinimal_noErrors() throws IOException {
    GameDefinition def = loader.load(EK_MINIMAL);
    List<String> issues = new GameValidator().validate(def);
    assertFalse(
        GameValidator.hasErrors(issues),
        () -> String.join("\n", issues));
  }

  @Test
  void authoredGameEngine_startsAndReachesAskAction() throws IOException {
    GameDefinition def = loader.load(EK_MINIMAL);
    AuthoredGameEngine engine = new AuthoredGameEngine(def, List.of(), new Random(1));
    engine.setPreviewDisableAiAuto(true);
    engine.start();
    settleUntilAwaitingInputOrStable(engine, 800);
    assertTrue(
        engine.interpreter().isAwaitingInput(),
        "Expected first player decision after setup + initial deal");
    assertTrue(
        engine.allowedActions().contains("playCard")
            && engine.allowedActions().contains("drawCard"));
  }

  @Test
  void playingNumericCard_forcesDraw_handSizeUnchanged() throws IOException {
    GameDefinition def = loader.load(EK_MINIMAL);
    int foundSeed = -1;
    for (int seed = 0; seed < 800; seed++) {
      if (tryNumericPlayInvariant(def, seed)) {
        foundSeed = seed;
        break;
      }
    }
    assertTrue(foundSeed >= 0, "Could not find a seed where pending hand has a number card");
  }

  @Test
  void playingSkip_noForcedDraw_handShrinksByOne() throws IOException {
    GameDefinition def = loader.load(EK_MINIMAL);
    int foundSeed = -1;
    for (int seed = 0; seed < 800; seed++) {
      if (trySkipPlayShrinksHand(def, seed)) {
        foundSeed = seed;
        break;
      }
    }
    assertTrue(foundSeed >= 0, "Could not find a seed where pending hand has a Skip card");
  }

  @Test
  void skipNext_neverSetTrue_afterSkipPlay() throws IOException {
    GameDefinition def = loader.load(EK_MINIMAL);
    for (int seed = 0; seed < 800; seed++) {
      AuthoredGameEngine engine = new AuthoredGameEngine(def, List.of(), new Random(seed));
      engine.setPreviewDisableAiAuto(true);
      engine.start();
      settleUntilAwaitingInputOrStable(engine, 800);
      if (!engine.interpreter().isAwaitingInput()) {
        continue;
      }
      String pid = engine.pendingPlayerId();
      Optional<CardInstance> skip = findCardWithRank(engine.gameState(), pid, "Skip");
      if (skip.isEmpty()) {
        continue;
      }
      engine.handleAction("playCard", Map.of("cardId", skip.get().instanceId()));
      settleUntilAwaitingInputOrStable(engine, 800);
      Object flag = engine.gameState().getVariable("skipNext");
      assertFalse(
          flag instanceof Boolean b && b,
          "skipNext should stay false when Skip has no skipNext card effect (seed=" + seed + ")");
      return;
    }
  }

  private boolean tryNumericPlayInvariant(GameDefinition def, int seed) throws IOException {
    AuthoredGameEngine engine = new AuthoredGameEngine(def, List.of(), new Random(seed));
    engine.setPreviewDisableAiAuto(true);
    engine.start();
    settleUntilAwaitingInputOrStable(engine, 800);
    if (!engine.interpreter().isAwaitingInput()) {
      return false;
    }
    String pid = engine.pendingPlayerId();
    Optional<CardInstance> num = findNumericRankCard(engine.gameState(), pid);
    if (num.isEmpty()) {
      return false;
    }
    GameState gs = engine.gameState();
    String zoneId = "hand_" + pid;
    int before = gs.zone(zoneId).size();
    engine.handleAction("playCard", Map.of("cardId", num.get().instanceId()));
    settleUntilAwaitingInputOrStable(engine, 800);
    int after = gs.zone(zoneId).size();
    assertEquals(
        before,
        after,
        "Playing a number removes one card then forced draw adds one (seed=" + seed + ")");
    return true;
  }

  private boolean trySkipPlayShrinksHand(GameDefinition def, int seed) throws IOException {
    AuthoredGameEngine engine = new AuthoredGameEngine(def, List.of(), new Random(seed));
    engine.setPreviewDisableAiAuto(true);
    engine.start();
    settleUntilAwaitingInputOrStable(engine, 800);
    if (!engine.interpreter().isAwaitingInput()) {
      return false;
    }
    String pid = engine.pendingPlayerId();
    Optional<CardInstance> skip = findCardWithRank(engine.gameState(), pid, "Skip");
    if (skip.isEmpty()) {
      return false;
    }
    GameState gs = engine.gameState();
    String zoneId = "hand_" + pid;
    int before = gs.zone(zoneId).size();
    engine.handleAction("playCard", Map.of("cardId", skip.get().instanceId()));
    settleUntilAwaitingInputOrStable(engine, 800);
    int after = gs.zone(zoneId).size();
    assertEquals(
        before - 1,
        after,
        "Skip ends turn without forced draw (seed=" + seed + ")");
    return true;
  }

  private static Optional<CardInstance> findNumericRankCard(GameState gs, String playerId) {
    String zoneId = "hand_" + playerId;
    if (!gs.hasZone(zoneId)) {
      return Optional.empty();
    }
    for (CardInstance ci : gs.zone(zoneId).cards()) {
      CardTemplate t = gs.getCardTemplate(ci.cardTypeId());
      if (t != null && NUMERIC_RANKS.contains(t.rank())) {
        return Optional.of(ci);
      }
    }
    return Optional.empty();
  }

  private static Optional<CardInstance> findCardWithRank(
      GameState gs, String playerId, String rank) {
    String zoneId = "hand_" + playerId;
    if (!gs.hasZone(zoneId)) {
      return Optional.empty();
    }
    for (CardInstance ci : gs.zone(zoneId).cards()) {
      CardTemplate t = gs.getCardTemplate(ci.cardTypeId());
      if (t != null && rank.equals(t.rank())) {
        return Optional.of(ci);
      }
    }
    return Optional.empty();
  }

  /**
   * Resolves display yields (deal/move) until awaiting input or no more progress (bounded).
   */
  private static void settleUntilAwaitingInputOrStable(AuthoredGameEngine engine, int maxSteps) {
    GameflowInterpreter ip = engine.interpreter();
    for (int i = 0; i < maxSteps; i++) {
      if (ip.isAwaitingInput()) {
        return;
      }
      if (ip.isYieldingForDisplay()) {
        ip.continueExecution();
        continue;
      }
      return;
    }
  }
}
