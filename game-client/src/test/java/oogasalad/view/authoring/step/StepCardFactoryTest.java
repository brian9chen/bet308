package oogasalad.view.authoring.step;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.Node;
import oogasalad.model.authoring.Step;
import oogasalad.model.sentence.StepSentenceFormatter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StepCardFactoryTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  @Test
  void buildCard_ShuffleActionStep_returnsNonNullNode() throws Exception {
    runOnFx(
        () -> {
          StepSentenceFormatter formatter = new StepSentenceFormatter();
          StepCardFactory factory =
              new StepCardFactory(formatter, StepEditorContext::empty, () -> null);
          List<Step> list =
              new ArrayList<>(List.of(new Step.Action("shuffle", Map.of("zone", "z"))));
          Node card =
              factory.buildCard(list.get(0), 0, list, 0, () -> {}, null);
          assertNotNull(card);
        });
  }

  @Test
  void buildCard_IfWithSetVarBranch_returnsNonNullNode() throws Exception {
    runOnFx(
        () -> {
          StepSentenceFormatter formatter = new StepSentenceFormatter();
          StepCardFactory factory =
              new StepCardFactory(formatter, StepEditorContext::empty, () -> null);
          Step.If ifStep =
              new Step.If(
                  "true",
                  List.of(new Step.Action("setVar", Map.of("variable", "a", "value", 1))),
                  List.of());
          List<Step> list = new ArrayList<>(List.of(ifStep));
          Node card = factory.buildCard(ifStep, 0, list, 0, () -> {}, null);
          assertNotNull(card);
        });
  }

  private static void runOnFx(Runnable body) throws Exception {
    CountDownLatch done = new CountDownLatch(1);
    AtomicReference<Throwable> err = new AtomicReference<>();
    Platform.runLater(
        () -> {
          try {
            body.run();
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
