package oogasalad.view.board.roundend;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import javafx.scene.image.Image;
import oogasalad.util.ResourcePaths;

/**
 * Resolves popup banner images from the classpath or from the data tree (same layout as other
 * bundled assets).
 *
 * @author Michael Setji
 */
final class RoundEndPopupImageLoader {

  private RoundEndPopupImageLoader() {}

  static Image load(String fileName) {
    URL url = RoundEndPopupImageLoader.class.getResource("/images/popups/" + fileName);
    if (url != null) {
      try (InputStream is = url.openStream()) {
        return new Image(is);
      } catch (IOException ignored) {
        return null;
      }
    }
    Path p = ResourcePaths.dataRoot().resolve("images/popups").resolve(fileName);
    if (Files.isRegularFile(p)) {
      try (InputStream is = Files.newInputStream(p)) {
        return new Image(is);
      } catch (IOException ignored) {
        return null;
      }
    }
    return null;
  }
}
