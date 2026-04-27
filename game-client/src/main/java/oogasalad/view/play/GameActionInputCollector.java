package oogasalad.view.play;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.function.Function;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Dialog;
import javafx.stage.Stage;
import oogasalad.model.interpreter.CardFilterEvaluator;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import oogasalad.model.engine.GameplaySession;

/**
 * Collects action input payloads from JavaFX dialogs for a gameplay session.
 *
 * @author Allen Yao
 */
final class GameActionInputCollector {

  private final GameplaySession session;
  private final ResourceBundle uiText;
  private final Stage primaryStage;

  GameActionInputCollector(GameplaySession session, ResourceBundle uiText, Stage primaryStage) {
    this.session = session;
    this.uiText = uiText;
    this.primaryStage = primaryStage;
  }

  Optional<Map<String, Object>> collectActionPayload(
      String actionName, List<Map<String, Object>> inputs, Function<String, String> labelFormatter) {
    Map<String, Object> data = new HashMap<>();
    String title = labelFormatter.apply(actionName);

    for (Map<String, Object> inputDef : inputs) {
      String name = String.valueOf(inputDef.get("name"));
      String label = inputDef.containsKey("label")
          ? String.valueOf(inputDef.get("label")) : name;

      Optional<String> value = collectInputValue(inputDef, title, label);
      if (value.isEmpty()) {
        return Optional.empty();
      }
      data.put(name, value.get());
    }

    return Optional.of(data);
  }

  private Optional<String> collectInputValue(
      Map<String, Object> inputDef, String title, String label) {
    String type = String.valueOf(inputDef.get("type"));
    return switch (type) {
      case "card" -> collectCardChoice(inputDef, title, label);
      default -> collectEnumeratedChoice(type, title, label);
    };
  }

  private Optional<String> collectCardChoice(
      Map<String, Object> inputDef, String title, String label) {
    String zoneId = resolveZone(inputDef);
    String filter = inputDef.containsKey("filter")
        ? String.valueOf(inputDef.get("filter")) : null;
    Map<String, String> cardChoices = buildCardChoices(zoneId, filter);
    if (cardChoices.isEmpty()) {
      return Optional.of("");
    }
    return promptStringChoice(title, label, new ArrayList<>(cardChoices.keySet()))
        .map(cardChoices::get);
  }

  private Optional<String> collectEnumeratedChoice(String type, String title, String label) {
    List<String> choices = resolveInputChoices(type);
    if (choices.isEmpty()) {
      return Optional.of("");
    }
    return promptStringChoice(title, label, choices);
  }

  private Optional<String> promptStringChoice(String title, String header, List<String> choices) {
    ChoiceDialog<String> dialog = new ChoiceDialog<>(choices.getFirst(), choices);
    dialog.setTitle(title);
    dialog.setHeaderText(header);
    dialog.setContentText(uiText.getString("common.choosePrompt"));
    styleDialog(dialog);
    return dialog.showAndWait();
  }

  private String resolveZone(Map<String, Object> inputDef) {
    String playerId = session.pendingPlayerId();
    String raw = String.valueOf(inputDef.getOrDefault("zone", "hand"))
        .replace("$player.id", playerId)
        .replace("$currentPlayer", playerId);
    // Interpolate any remaining $variable references (e.g. $opponent, computed earlier in the
    // phase). Without this, askAction inputs that target dynamic per-player zones silently fail
    // with no choices, and the input variable ends up empty.
    return session.expressionEvaluator().interpolate(raw);
  }

  private Map<String, String> buildCardChoices(String zoneId, String filter) {
    Map<String, String> choices = new LinkedHashMap<>();
    GameState gs = session.gameState();
    if (!gs.hasZone(zoneId)) {
      return choices;
    }
    ExpressionEvaluator eval = session.expressionEvaluator();
    for (var ci : gs.zone(zoneId).cards()) {
      var template = gs.getCardTemplate(ci.cardTypeId());
      if (filter != null && template != null && !CardFilterEvaluator.matches(gs, eval, template, filter)) {
        continue;
      }
      String display = template != null ? template.name() : ci.cardTypeId();
      choices.put(
          String.format(uiText.getString("game.cardChoiceFormat"), display, ci.instanceId()),
          ci.instanceId());
    }
    return choices;
  }

  private List<String> resolveInputChoices(String type) {
    return switch (type) {
      case "player" -> session.gameState().turnOrder().stream()
          .filter(id -> !id.equals(session.pendingPlayerId()))
          .toList();
      case "rank" -> session.gameState().definition().cardTypes().values().stream()
          .map(ct -> ct.rank()).distinct().toList();
      case "color" -> session.gameState().definition().cardTypes().values().stream()
          .map(ct -> ct.suit()).filter(s -> !"Wild".equals(s)).distinct().toList();
      default -> List.of();
    };
  }

  private void styleDialog(Dialog<?> dialog) {
    if (primaryStage.getScene() != null) {
      dialog.getDialogPane().getStylesheets()
          .addAll(primaryStage.getScene().getStylesheets());
    }
  }
}
