package oogasalad.view.board.roundend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class RoundEndOutcomeCatalogTest {

  @Test
  void defaults_Catalog_fiveEngineTokensInStableOrder() {
    RoundEndOutcomeCatalog catalog = RoundEndOutcomeCatalog.defaults();
    List<RoundEndOutcomeSpec> specs = catalog.specs();
    assertEquals(5, specs.size());
    assertEquals("WIN", specs.get(0).engineToken());
    assertEquals("LOSE", specs.get(1).engineToken());
    assertEquals("PUSH", specs.get(2).engineToken());
    assertEquals("BUST", specs.get(3).engineToken());
    assertEquals("FOLD", specs.get(4).engineToken());
  }

  @Test
  void defaults_BannerStyleClasses_fiveTableRoundEndTagsInTokenOrder() {
    RoundEndOutcomeCatalog catalog = RoundEndOutcomeCatalog.defaults();
    List<String> classes = catalog.bannerStyleClasses();
    assertEquals(5, classes.size());
    assertEquals("table-round-end-win", classes.get(0));
    assertEquals("table-round-end-lose", classes.get(1));
    assertEquals("table-round-end-push", classes.get(2));
    assertEquals("table-round-end-bust", classes.get(3));
    assertEquals("table-round-end-fold", classes.get(4));
  }

  @Test
  void constructor_EmptySpecList_throwsIllegalArgument() {
    IllegalArgumentException ex =
        assertThrows(IllegalArgumentException.class, () -> new RoundEndOutcomeCatalog(List.of()));
    assertEquals("specs must not be empty", ex.getMessage());
  }

  @Test
  void constructor_DuplicateEngineTokens_throwsIllegalArgument() {
    List<RoundEndOutcomeSpec> dup =
        List.of(
            new RoundEndOutcomeSpec("A", "a.png", "k.a", "style-a"),
            new RoundEndOutcomeSpec("A", "b.png", "k.b", "style-b"));
    IllegalArgumentException ex =
        assertThrows(IllegalArgumentException.class, () -> new RoundEndOutcomeCatalog(dup));
    assertEquals("duplicate engine token: A", ex.getMessage());
  }

  @Test
  void constructor_NullSpecList_throwsNullPointer() {
    assertThrows(NullPointerException.class, () -> new RoundEndOutcomeCatalog(null));
  }

  @Test
  void isOverlayResult_NullEmptyOrUnknown_returnsFalse() {
    RoundEndOutcomeCatalog catalog = RoundEndOutcomeCatalog.defaults();
    assertFalse(catalog.isOverlayResult(null));
    assertFalse(catalog.isOverlayResult(""));
    assertFalse(catalog.isOverlayResult("UNKNOWN"));
  }

  @Test
  void isOverlayResult_RegisteredDefaultTokens_returnsTrue() {
    RoundEndOutcomeCatalog catalog = RoundEndOutcomeCatalog.defaults();
    for (RoundEndOutcomeSpec s : catalog.specs()) {
      assertTrue(catalog.isOverlayResult(s.engineToken()), s.engineToken());
    }
  }

  @Test
  void spec_UnknownToken_returnsEmpty() {
    assertTrue(RoundEndOutcomeCatalog.defaults().spec("NOPE").isEmpty());
  }

  @Test
  void spec_WinToken_returnsImageKeysAndStyleClass() {
    RoundEndOutcomeCatalog catalog = RoundEndOutcomeCatalog.defaults();
    RoundEndOutcomeSpec win =
        catalog
            .spec("WIN")
            .orElseThrow(() -> new AssertionError("WIN should be registered"));
    assertEquals("win.png", win.popupImageFileName());
    assertEquals("outcome.win", win.messageBundleKey());
    assertEquals("table-round-end-win", win.bannerStyleClass());
  }
}
