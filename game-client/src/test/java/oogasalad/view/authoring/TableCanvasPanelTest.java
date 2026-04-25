package oogasalad.view.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import oogasalad.model.authoring.DeckDefinition;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.authoring.ZoneDefinition.EffectRole;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * API and state behavior of {@link TableCanvasPanel} (refactored replacement for DeckPanel +
 * ZonePanel).
 */
class TableCanvasPanelTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  @Test
  void load_EmptyModel_allBuildMapsAndRanksEmpty() throws Exception {
    CountDownLatch done = new CountDownLatch(1);
    AtomicReference<Throwable> err = new AtomicReference<>();
    Platform.runLater(
        () -> {
          try {
            TableCanvasPanel panel = new TableCanvasPanel();
            panel.load(Map.of(), Map.of(), null, Map.of(), Map.of());
            assertTrue(panel.buildZones().isEmpty());
            assertTrue(panel.buildDecks().isEmpty());
            assertTrue(panel.buildRankValues().isEmpty());
            assertTrue(panel.buildAuthoringZoneLayout().isEmpty());
            assertTrue(panel.getDiscoveredRanks().isEmpty());
            assertNull(panel.buildDeckSource());
          } catch (Throwable t) {
            err.set(t);
          } finally {
            done.countDown();
          }
        });
    assertTrue(done.await(5, TimeUnit.SECONDS));
    assertNull(err.get());
  }

  @Test
  void load_ZonesDecksAndRanks_buildOutputMatchesInput() throws Exception {
    CountDownLatch done = new CountDownLatch(1);
    AtomicReference<Throwable> err = new AtomicReference<>();
    Platform.runLater(
        () -> {
          try {
            ZoneDefinition z =
                new ZoneDefinition(
                    "drawPile", null, Map.of("default", "faceDown"), "stack", false);
            Map<String, ZoneDefinition> zoneMap = new LinkedHashMap<>();
            zoneMap.put("drawPile", z);

            DeckDefinition deck =
                new DeckDefinition(
                    "main",
                    new ArrayList<>(),
                    new DeckDefinition.ShuffleConfig("random"),
                    new DeckDefinition.DrawConfig("top"),
                    new DeckDefinition.ReshuffleConfig(false));
            Map<String, DeckDefinition> decks = Map.of("main", deck);

            Map<String, List<Integer>> ranks = Map.of("Ace", List.of(1, 11));

            TableCanvasPanel panel = new TableCanvasPanel();
            panel.load(zoneMap, decks, null, ranks, Map.of());

            assertEquals(1, panel.buildZones().size());
            assertEquals(z.visibility(), panel.buildZones().get("drawPile").visibility());
            assertEquals(1, panel.buildDecks().size());
            assertEquals("random", panel.buildDecks().get("main").shuffle().strategy());
            assertEquals(List.of(1, 11), panel.buildRankValues().get("Ace"));
          } catch (Throwable t) {
            err.set(t);
          } finally {
            done.countDown();
          }
        });
    assertTrue(done.await(5, TimeUnit.SECONDS));
    assertNull(err.get());
  }

  @Test
  void load_ZoneWithLayoutMap_buildLayoutRoundTripsCoords() throws Exception {
    CountDownLatch done = new CountDownLatch(1);
    AtomicReference<Throwable> err = new AtomicReference<>();
    Platform.runLater(
        () -> {
          try {
            ZoneDefinition z =
                new ZoneDefinition(
                    "drawPile", null, Map.of("default", "faceDown"), "stack", false);
            Map<String, List<Double>> layout = Map.of("drawPile", List.of(0.2, 0.4));

            TableCanvasPanel panel = new TableCanvasPanel();
            panel.load(Map.of("drawPile", z), Map.of(), null, Map.of(), layout);

            Map<String, List<Double>> out = panel.buildAuthoringZoneLayout();
            assertEquals(0.2, out.get("drawPile").get(0), 1e-9);
            assertEquals(0.4, out.get("drawPile").get(1), 1e-9);
          } catch (Throwable t) {
            err.set(t);
          } finally {
            done.countDown();
          }
        });
    assertTrue(done.await(5, TimeUnit.SECONDS));
    assertNull(err.get());
  }

  @Test
  void load_ZonesWithEffectRoles_roundTripsPlayHandAndNone() throws Exception {
    CountDownLatch done = new CountDownLatch(1);
    AtomicReference<Throwable> err = new AtomicReference<>();
    Platform.runLater(
        () -> {
          try {
            ZoneDefinition discard =
                new ZoneDefinition(
                    "discardPile",
                    null,
                    Map.of("default", "faceUp"),
                    "stack",
                    false,
                    EffectRole.PLAY);
            ZoneDefinition hand =
                new ZoneDefinition(
                    "hand",
                    null,
                    Map.of("default", "faceUp"),
                    "list",
                    true,
                    EffectRole.HAND);
            ZoneDefinition draw =
                new ZoneDefinition(
                    "drawPile",
                    null,
                    Map.of("default", "faceDown"),
                    "stack",
                    false,
                    EffectRole.NONE);

            Map<String, ZoneDefinition> zoneMap = new LinkedHashMap<>();
            zoneMap.put("drawPile", draw);
            zoneMap.put("discardPile", discard);
            zoneMap.put("hand", hand);

            TableCanvasPanel panel = new TableCanvasPanel();
            panel.load(zoneMap, Map.of(), null, Map.of(), Map.of());

            Map<String, ZoneDefinition> built = panel.buildZones();
            assertEquals(EffectRole.PLAY, built.get("discardPile").effectRole());
            assertEquals(EffectRole.HAND, built.get("hand").effectRole());
            assertEquals(EffectRole.NONE, built.get("drawPile").effectRole());
          } catch (Throwable t) {
            err.set(t);
          } finally {
            done.countDown();
          }
        });
    assertTrue(done.await(5, TimeUnit.SECONDS));
    assertNull(err.get());
  }

  @Test
  void load_LegacyZoneWithoutEffectRole_buildsWithNone() throws Exception {
    CountDownLatch done = new CountDownLatch(1);
    AtomicReference<Throwable> err = new AtomicReference<>();
    Platform.runLater(
        () -> {
          try {
            ZoneDefinition legacy =
                new ZoneDefinition(
                    "hand", null, Map.of("default", "faceUp"), "list", true);

            TableCanvasPanel panel = new TableCanvasPanel();
            panel.load(
                Map.of("hand", legacy), Map.of(), null, Map.of(), Map.of());

            assertEquals(EffectRole.NONE, panel.buildZones().get("hand").effectRole());
          } catch (Throwable t) {
            err.set(t);
          } finally {
            done.countDown();
          }
        });
    assertTrue(done.await(5, TimeUnit.SECONDS));
    assertNull(err.get());
  }

  @Test
  void load_MiniCardJsonFile_discoverRanksInFileOrder(@TempDir Path dir)
      throws Exception {
    Path cardFile = dir.resolve("mini_cards.json");
    Files.writeString(
        cardFile,
        """
        {
          "cards": [
            { "suit": "Hearts", "rank": "Ace" },
            { "suit": "Hearts", "rank": "King" }
          ]
        }
        """,
        StandardCharsets.UTF_8);

    CountDownLatch done = new CountDownLatch(1);
    AtomicReference<Throwable> err = new AtomicReference<>();
    Platform.runLater(
        () -> {
          try {
            TableCanvasPanel panel = new TableCanvasPanel();
            panel.load(Map.of(), Map.of(), cardFile.toString(), Map.of(), Map.of());
            List<String> ranks = panel.getDiscoveredRanks();
            assertEquals(List.of("Ace", "King"), ranks);
          } catch (Throwable t) {
            err.set(t);
          } finally {
            done.countDown();
          }
        });
    assertTrue(done.await(5, TimeUnit.SECONDS));
    assertNull(err.get());
  }
}
