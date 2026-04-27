package oogasalad.view.screens;

import oogasalad.view.screens.AvatarCatalog;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AvatarCatalogTest {

  @Test
  void selectableAvatarIds_StableList_FoxOwlPandaOrder() {
    assertEquals(
        java.util.List.of("fox", "owl", "panda"), AvatarCatalog.selectableAvatarIds());
  }

  @Test
  void imageClasspathUrl_FoxOwlPanda_ExpectedResourcePaths() {
    assertTrue(AvatarCatalog.imageClasspathUrlForAvatarId("fox").isPresent());
    assertEquals("/avatars/poker_king.jpg", AvatarCatalog.imageClasspathUrlForAvatarId("fox").get());
    assertEquals("/avatars/lucky_rabbit.jpg", AvatarCatalog.imageClasspathUrlForAvatarId("owl").get());
    assertEquals("/avatars/bluffing_frog.jpg", AvatarCatalog.imageClasspathUrlForAvatarId("panda").get());
  }

  @Test
  void imageClasspathUrl_UnknownIdOrNull_EmptyOptional() {
    assertTrue(AvatarCatalog.imageClasspathUrlForAvatarId("robot").isEmpty());
    assertTrue(AvatarCatalog.imageClasspathUrlForAvatarId(null).isEmpty());
  }
}
