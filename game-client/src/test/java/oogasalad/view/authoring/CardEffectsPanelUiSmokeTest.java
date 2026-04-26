package oogasalad.view.authoring;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;
import java.util.Map;
import javafx.application.Platform;
import javafx.scene.control.Button;
import oogasalad.model.authoring.CardEffect;
import oogasalad.model.authoring.CardEffect.EffectDescriptor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testfx.util.WaitForAsyncUtils;

class CardEffectsPanelUiSmokeTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  @Test
  void loadMergeBuildAndValidate_RunsWithoutThrowing() {
    CardEffectsPanel panel = new CardEffectsPanel();

    CardEffect skip =
        new CardEffect("onPlay", List.of(new EffectDescriptor("skipNext", Map.of())));

    Platform.runLater(() -> {
      panel.load(Map.of("A", skip));
      panel.merge(Map.of("K", skip));
      panel.setRankSupplier(() -> List.of("A", "K", "Q"));
    });
    WaitForAsyncUtils.waitForFxEvents();

    Map<String, CardEffect> built = panel.build();
    assertNotNull(built.get("A"));
    assertNotNull(built.get("K"));

    // Built-in effect should validate cleanly.
    assertFalse(panel.validationErrors().stream().anyMatch(s -> s.contains("[A]")));

    Platform.runLater(() -> panel.lookupAll(".button").stream()
        .filter(n -> n instanceof Button b && b.getText().contains("Add Rank"))
        .map(n -> (Button) n)
        .findFirst()
        .ifPresent(Button::fire));
    WaitForAsyncUtils.waitForFxEvents();
  }
}

