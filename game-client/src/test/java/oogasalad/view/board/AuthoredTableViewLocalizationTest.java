package oogasalad.view.board;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.ResourceBundle;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class AuthoredTableViewLocalizationTest {

  @BeforeAll
  static void initJavaFx() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  @Test
  void constructor_spanishBundle_doesNotShowEnglishFallbackZoneLabels() {
    GameState state = gameStateWithSharedZones();
    ResourceBundle uiText = ResourceBundle.getBundle("i18n.Spanish");

    AuthoredTableView tableView =
        new AuthoredTableView(
            state, 72, "P1", uiText, new RowsSeatLayout(), new PlainPoolDisplay(state, uiText));

    List<String> labels = collectLabelTexts(tableView);
    assertTrue(
        labels.stream().anyMatch(text -> text.startsWith("Mazo: ")),
        () -> "Expected Spanish draw-pile label to confirm bundle is active: " + labels);
    assertFalse(
        labels.contains("Community Cards"),
        () -> "Community cards label is still falling back to the English zone id: " + labels);
    assertFalse(
        labels.contains("Dealer Hand"),
        () -> "Dealer hand label is still falling back to the English zone id: " + labels);
    assertFalse(
        labels.contains("Discard Pile"),
        () -> "Discard pile label is still falling back to the English zone id: " + labels);
  }

  private static GameState gameStateWithSharedZones() {
    Map<String, ZoneDefinition> zones = new LinkedHashMap<>();
    zones.put("drawPile", new ZoneDefinition("drawPile", null, Map.of(), "stack", false));
    zones.put(
        "communityCards", new ZoneDefinition("communityCards", null, Map.of(), "stack", false));
    zones.put("dealerHand", new ZoneDefinition("dealerHand", null, Map.of(), "stack", false));
    zones.put("discardPile", new ZoneDefinition("discardPile", null, Map.of(), "stack", false));

    GameDefinition definition =
        new GameDefinition(Map.of(), Map.of(), zones, Map.of(), null, Map.of(), List.of(), Map.of());
    return new GameState(definition, List.of(), new Random(1));
  }

  private static List<String> collectLabelTexts(Node root) {
    List<String> labels = new ArrayList<>();
    collectLabelTexts(root, labels);
    return labels;
  }

  private static void collectLabelTexts(Node node, List<String> labels) {
    if (node instanceof Label label) {
      labels.add(label.getText());
    }
    if (node instanceof Parent parent) {
      for (Node child : parent.getChildrenUnmodifiable()) {
        collectLabelTexts(child, labels);
      }
    }
  }
}
