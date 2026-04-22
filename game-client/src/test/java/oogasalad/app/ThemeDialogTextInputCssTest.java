package oogasalad.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.DialogPane;
import javafx.scene.control.TextField;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.text.Text;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ThemeDialogTextInputCssTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }

  @Test
  void dialogPaneTextFieldAppliesReadableTextFillFromGameStylesheet() throws Exception {
    CountDownLatch latch = new CountDownLatch(1);
    AtomicReference<Paint> resolvedTextFill = new AtomicReference<>();

    Platform.runLater(
        () -> {
          DialogPane dialogPane = new DialogPane();
          TextField chipDeltaStyleProbe = new TextField("0");
          dialogPane.setContent(chipDeltaStyleProbe);
          Scene scene = new Scene(dialogPane, 360, 200);
          var stylesheetUrl = ThemeDialogTextInputCssTest.class.getResource("/css/game.css");
          assertNotNull(stylesheetUrl, "game.css must be on the test classpath");
          scene.getStylesheets().add(stylesheetUrl.toExternalForm());
          dialogPane.applyCss();
          dialogPane.layout();
          chipDeltaStyleProbe.applyCss();
          chipDeltaStyleProbe.layout();
          Node textGraphic = chipDeltaStyleProbe.lookup(".text");
          Paint fillFromSkinTextNode =
              textGraphic instanceof Text typedGlyph ? typedGlyph.getFill() : null;
          resolvedTextFill.set(fillFromSkinTextNode);
          latch.countDown();
        });

    assertEquals(
        true,
        latch.await(5, TimeUnit.SECONDS),
        "JavaFX runnable did not finish within timeout");

    Paint textFill = resolvedTextFill.get();
    assertNotNull(textFill, "TextField text fill should be resolved after CSS application");
    assertEquals(Color.web("#eceff1"), textFill);
  }
}
