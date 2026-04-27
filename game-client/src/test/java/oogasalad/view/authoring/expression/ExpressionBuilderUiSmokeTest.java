package oogasalad.view.authoring.expression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testfx.util.WaitForAsyncUtils;

class ExpressionBuilderUiSmokeTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  @Test
  void setExpression_updatesField_andBuildsPreviewWithoutThrowing() {
    ExpressionBuilder builder = new ExpressionBuilder();

    Platform.runLater(() -> builder.setExpression("min(1, 2) + max(3, 4)"));
    WaitForAsyncUtils.waitForFxEvents();

    assertEquals("min(1, 2) + max(3, 4)", builder.getExpression());

    TextField field = builder.expressionField();
    assertNotNull(field);
    assertTrue(field.getText().contains("min"));
  }

  @Test
  void quickInsertButtons_canBeFired() {
    ExpressionBuilder builder = new ExpressionBuilder();

    Platform.runLater(() -> builder.lookupAll(".button").stream()
        .filter(n -> n instanceof Button)
        .map(n -> (Button) n)
        .limit(3)
        .forEach(Button::fire));
    WaitForAsyncUtils.waitForFxEvents();

    assertNotNull(builder.getExpression());
  }
}

