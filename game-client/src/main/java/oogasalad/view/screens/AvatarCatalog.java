package oogasalad.view.screens;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.shape.Circle;

/**
 * Single source for selectable avatar ids, classpath image paths, and circular ImageView widgets
 * used on the splash profile FAB and the account profile screen.
 */
public final class AvatarCatalog {

  private static final LinkedHashMap<String, String> AVATAR_ID_TO_CLASSPATH_RESOURCE =
      new LinkedHashMap<>();

  static {
    AVATAR_ID_TO_CLASSPATH_RESOURCE.put("fox", "/avatars/poker_king.jpg");
    AVATAR_ID_TO_CLASSPATH_RESOURCE.put("owl", "/avatars/lucky_rabbit.jpg");
    AVATAR_ID_TO_CLASSPATH_RESOURCE.put("panda", "/avatars/bluffing_frog.jpg");
  }

  private AvatarCatalog() {
  }

  public static List<String> selectableAvatarIds() {
    return List.copyOf(AVATAR_ID_TO_CLASSPATH_RESOURCE.keySet());
  }

  public static Optional<String> imageClasspathUrlForAvatarId(String avatarId) {
    if (avatarId == null) {
      return Optional.empty();
    }
    String path = AVATAR_ID_TO_CLASSPATH_RESOURCE.get(avatarId);
    return path == null ? Optional.empty() : Optional.of(path);
  }

  /**
   * Loads a circular clipped avatar image for known bundled ids, then {@code fox} as fallback when
   * the server id has no art (e.g. {@code default}).
   */
  public static Optional<ImageView> circularBundledAvatarImageView(
      String avatarId, double diameterPx) {
    Optional<ImageView> primary = circularAvatarForSingleId(avatarId, diameterPx);
    if (primary.isPresent()) {
      return primary;
    }
    return circularAvatarForSingleId("fox", diameterPx);
  }

  private static Optional<ImageView> circularAvatarForSingleId(String avatarId, double diameterPx) {
    return loadBundledAvatarImage(avatarId, diameterPx, diameterPx)
        .map(
            image -> {
              ImageView imageView = new ImageView(image);
              imageView.setFitWidth(diameterPx);
              imageView.setFitHeight(diameterPx);
              double radius = diameterPx / 2;
              imageView.setClip(new Circle(radius, radius, radius));
              return imageView;
            });
  }

  private static Optional<Image> loadBundledAvatarImage(
      String avatarId, double widthPx, double heightPx) {
    Optional<String> path = imageClasspathUrlForAvatarId(avatarId);
    if (path.isEmpty()) {
      return Optional.empty();
    }
    var url = AvatarCatalog.class.getResource(path.get());
    if (url == null) {
      return Optional.empty();
    }
    return Optional.of(new Image(url.toExternalForm(), widthPx, heightPx, true, true));
  }
}
