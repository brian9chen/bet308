package oogasalad.view.board.roundend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class RoundEndOutcomeSpecTest {

  @Test
  void record_accessors() {
    RoundEndOutcomeSpec spec =
        new RoundEndOutcomeSpec("win", "trophy.png", "roundEnd.win", "banner-win");
    assertEquals("win", spec.engineToken());
    assertEquals("trophy.png", spec.popupImageFileName());
    assertEquals("roundEnd.win", spec.messageBundleKey());
    assertEquals("banner-win", spec.bannerStyleClass());
  }

  @Test
  void record_equalsByComponents() {
    RoundEndOutcomeSpec a =
        new RoundEndOutcomeSpec("x", "a.png", "key.a", "css-a");
    RoundEndOutcomeSpec same =
        new RoundEndOutcomeSpec("x", "a.png", "key.a", "css-a");
    RoundEndOutcomeSpec other =
        new RoundEndOutcomeSpec("y", "a.png", "key.a", "css-a");
    assertEquals(a, same);
    assertEquals(a.hashCode(), same.hashCode());
    assertNotEquals(a, other);
  }
}
