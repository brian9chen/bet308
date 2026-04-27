package oogasalad.view.authoring.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.layout.HBox;
import oogasalad.model.authoring.Step;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testfx.util.WaitForAsyncUtils;

class StepEditorPanelUiSmokeTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  @Test
  void addToolbar_addsDifferentDefaultStepTypes_andNotifiesChange() {
    StepEditorPanel panel = new StepEditorPanel();
    AtomicReference<List<Step>> latest = new AtomicReference<>();

    Platform.runLater(() -> panel.loadSteps(new ArrayList<>(), latest::set));
    WaitForAsyncUtils.waitForFxEvents();

    HBox toolbar = (HBox) panel.getChildren().getFirst();
    @SuppressWarnings("unchecked")
    ComboBox<String> typeSelector = (ComboBox<String>) toolbar.getChildren().getFirst();
    Button addBtn = (Button) toolbar.getChildren().get(1);

    Platform.runLater(addBtn::fire);
    WaitForAsyncUtils.waitForFxEvents();

    assertNotNull(latest.get());
    assertEquals(1, latest.get().size());
    assertTrue(latest.get().getFirst() instanceof Step.Action);

    Platform.runLater(() -> {
      typeSelector.setValue("If");
      addBtn.fire();
      typeSelector.setValue("While");
      addBtn.fire();
      typeSelector.setValue("ForEach");
      addBtn.fire();
      typeSelector.setValue("Call");
      addBtn.fire();
    });
    WaitForAsyncUtils.waitForFxEvents();

    assertEquals(5, latest.get().size());
    assertTrue(latest.get().get(1) instanceof Step.If);
    assertTrue(latest.get().get(2) instanceof Step.While);
    assertTrue(latest.get().get(3) instanceof Step.ForEach);
    assertTrue(latest.get().get(4) instanceof Step.Call);
  }

  @Test
  void loadSteps_rendersNestedBlocks_withoutThrowing() {
    StepEditorPanel panel = new StepEditorPanel();
    List<Step> steps =
        List.of(
            new Step.If(
                "true",
                List.of(new Step.Action("deal", Map.of("from", "drawPile"))),
                List.of()),
            new Step.While(
                "false",
                List.of(new Step.Call("myProcedure", Map.of("arg", 1)))));

    Platform.runLater(() -> panel.loadSteps(steps, s -> {}));
    WaitForAsyncUtils.waitForFxEvents();

    // Root children: toolbar + scroll pane
    assertEquals(2, panel.getChildren().size());
    Node second = panel.getChildren().get(1);
    assertNotNull(second);
  }
}

