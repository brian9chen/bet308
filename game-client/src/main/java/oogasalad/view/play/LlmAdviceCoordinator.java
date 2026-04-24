package oogasalad.view.play;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.concurrent.ExecutorService;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.stage.Stage;
import oogasalad.model.advice.LLMAdviceResult;
import oogasalad.model.engine.AuthoredGameEngine;

/**
 * Coordinates LLM advice requests and optional application of suggested actions.
 *
 * @author Allen Yao
 */
final class LlmAdviceCoordinator {

  private final ResourceBundle uiText;
  private final Stage primaryStage;
  private final ExecutorService aiExecutor;
  private volatile boolean adviceRequestInFlight;

  LlmAdviceCoordinator(ResourceBundle uiText, Stage primaryStage, ExecutorService aiExecutor) {
    this.uiText = uiText;
    this.primaryStage = primaryStage;
    this.aiExecutor = aiExecutor;
  }

  boolean isAdviceRequestInFlight() {
    return adviceRequestInFlight;
  }

  void requestAdvice(
      AuthoredGameEngine engine,
      String playerId,
      Button trigger,
      BiConsumer<String, List<Map<String, Object>>> actionWithDialogsHandler,
      Consumer<String> simpleActionHandler) {
    if (adviceRequestInFlight
        || !engine.isAwaitingInput()
        || !playerId.equals(engine.pendingPlayerId())) {
      return;
    }
    List<String> legalActions = engine.allowedActions();
    if (legalActions == null || legalActions.isEmpty()) {
      return;
    }
    adviceRequestInFlight = true;
    trigger.setDisable(true);
    trigger.setText(uiText.getString("game.askAiLoading"));

    aiExecutor.execute(() -> {
      LLMAdviceResult result = engine.requestLLMAdvice(playerId, List.copyOf(legalActions));
      Platform.runLater(() -> {
        adviceRequestInFlight = false;
        trigger.setDisable(false);
        trigger.setText(uiText.getString("game.askAi"));
        if (engine.isAwaitingInput() && playerId.equals(engine.pendingPlayerId())) {
          showAdviceDialog(engine, result, actionWithDialogsHandler, simpleActionHandler);
        }
      });
    });
  }

  private void showAdviceDialog(
      AuthoredGameEngine engine,
      LLMAdviceResult result,
      BiConsumer<String, List<Map<String, Object>>> actionWithDialogsHandler,
      Consumer<String> simpleActionHandler) {
    String suggested = result.suggestedAction();
    boolean canApply = suggested != null
        && engine.allowedActions() != null
        && engine.allowedActions().contains(suggested);
    String content = buildAdviceText(result);

    if (!canApply) {
      showInfoAdviceDialog(content);
      return;
    }
    if (userChoosesToApply(content)) {
      applySuggestion(engine, result, suggested, actionWithDialogsHandler, simpleActionHandler);
    }
  }

  private String buildAdviceText(LLMAdviceResult result) {
    StringBuilder sb = new StringBuilder();
    sb.append(
        String.format(
            uiText.getString("game.llmAdvice.suggestedAction"),
            result.suggestedAction() == null
                ? uiText.getString("common.unknown")
                : result.suggestedAction()));
    if (result.actionData().containsKey("raiseAmount")) {
      sb.append(" ").append(result.actionData().get("raiseAmount"));
    }
    sb.append("\n").append(String.format(uiText.getString("game.llmAdvice.confidence"), result.confidence()));
    sb.append("\n\n").append(result.rationale());
    return sb.toString();
  }

  private void showInfoAdviceDialog(String content) {
    Alert info = new Alert(Alert.AlertType.INFORMATION, content, ButtonType.OK);
    info.setTitle(uiText.getString("game.llmAdvice.title"));
    info.setHeaderText(uiText.getString("game.llmAdvice.suggestionOnly"));
    styleDialog(info);
    info.showAndWait();
  }

  private boolean userChoosesToApply(String content) {
    ButtonType applyChoice = new ButtonType(uiText.getString("game.llmAdvice.applySuggestion"));
    Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, content,
        applyChoice, new ButtonType(uiText.getString("game.llmAdvice.keepChoosing")));
    confirm.setTitle(uiText.getString("game.llmAdvice.title"));
    confirm.setHeaderText(uiText.getString("game.llmAdvice.applyPrompt"));
    styleDialog(confirm);
    return confirm.showAndWait()
        .filter(bt -> bt == applyChoice)
        .isPresent();
  }

  @SuppressWarnings("unchecked")
  private void applySuggestion(
      AuthoredGameEngine engine,
      LLMAdviceResult result,
      String suggested,
      BiConsumer<String, List<Map<String, Object>>> actionWithDialogsHandler,
      Consumer<String> simpleActionHandler) {
    Map<String, Object> data = result.actionData().isEmpty()
        ? null : new HashMap<>(result.actionData());
    Map<String, Object> pendingInputs = engine.pendingActionInputs();
    List<Map<String, Object>> inputs = pendingInputs != null
        ? (List<Map<String, Object>>) pendingInputs.get(suggested) : null;

    if (inputs != null && !inputs.isEmpty() && (data == null || data.isEmpty())) {
      actionWithDialogsHandler.accept(suggested, inputs);
    } else {
      engine.handleAction(suggested, data);
      simpleActionHandler.accept(suggested);
    }
  }

  private void styleDialog(Dialog<?> dialog) {
    if (primaryStage.getScene() != null) {
      dialog.getDialogPane().getStylesheets()
          .addAll(primaryStage.getScene().getStylesheets());
    }
  }
}
