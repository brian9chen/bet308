package oogasalad.view.authoring.expression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testfx.util.WaitForAsyncUtils;

class ConditionBuilderPanelUiSmokeTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  @Test
  void loadBlank_buildProducesNonNullString() {
    ConditionBuilderPanel panel = new ConditionBuilderPanel();
    AtomicReference<String> latest = new AtomicReference<>();

    Platform.runLater(() -> panel.load("", latest::set));
    WaitForAsyncUtils.waitForFxEvents();

    String built = panel.build();
    assertNotNull(built);
  }

  @Test
  void rawToggle_allowsDirectEditingAndBuildReturnsRaw() {
    ConditionBuilderPanel panel = new ConditionBuilderPanel();

    // Load an expression the structured parser cannot round-trip so raw mode is selected.
    Platform.runLater(() -> panel.load("not a structured condition expression", s -> {}));
    WaitForAsyncUtils.waitForFxEvents();

    Platform.runLater(() -> panel.lookupAll(".step-expression-field").forEach(n -> {
      if (n instanceof javafx.scene.control.TextField tf) {
        tf.setText("true && false");
      }
    }));
    WaitForAsyncUtils.waitForFxEvents();

    assertEquals("true && false", panel.build());
  }
}

