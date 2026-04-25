package oogasalad.view.authoring;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PhaseTimelinePanelTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  @Test
  void load_EmptyPhasesOnFxThread_completesWithoutThrowable() throws Exception {
    CountDownLatch done = new CountDownLatch(1);
    AtomicReference<Throwable> err = new AtomicReference<>();
    Platform.runLater(
        () -> {
          try {
            PhaseTimelinePanel panel = new PhaseTimelinePanel();
            panel.load(List.of(), Map.of(), Map.of());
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
