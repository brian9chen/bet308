package oogasalad.view.play;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.function.BiConsumer;
import java.util.function.Function;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import oogasalad.model.ai.AIPlayerHandler;
import oogasalad.model.betting.ChipBettingState;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.runtime.PlayerState;
import oogasalad.view.betting.ChipBettingPanel;

/**
 * Renders and wires the dynamic gameplay action panel for the active player turn.
 *
 * @author Allen Yao
 */
final class ActionPanelController {

  private static final int PLAIN_ACTION_COLUMN_VGAP = 8;
  private static final int ACTION_BUTTON_MIN_HEIGHT = 36;
  private static final int AI_INDICATOR_SIZE = 28;
  private static final int AI_THINKING_HGAP = 10;
  private static final int CHIP_PANEL_TOP_MARGIN = 10;
  private static final int ASK_AI_TOP_MARGIN = 8;

  private final GameplaySession session;
  private final ChipBettingState chipBetting;
  private final ResourceBundle uiText;
  private final Stage primaryStage;
  private final LlmAdviceCoordinator llmAdviceCoordinator;
  private final Function<String, String> actionLabelFormatter;
  private final BiConsumer<String, List<Map<String, Object>>> actionWithDialogsHandler;
  private final Runnable onExitRequested;
  private final Runnable onActionApplied;

  ActionPanelController(
      GameplaySession session,
      ChipBettingState chipBetting,
      ResourceBundle uiText,
      Stage primaryStage,
      LlmAdviceCoordinator llmAdviceCoordinator,
      Function<String, String> actionLabelFormatter,
      BiConsumer<String, List<Map<String, Object>>> actionWithDialogsHandler,
      Runnable onExitRequested,
      Runnable onActionApplied) {
    this.session = session;
    this.chipBetting = chipBetting;
    this.uiText = uiText;
    this.primaryStage = primaryStage;
    this.llmAdviceCoordinator = llmAdviceCoordinator;
    this.actionLabelFormatter = actionLabelFormatter;
    this.actionWithDialogsHandler = actionWithDialogsHandler;
    this.onExitRequested = onExitRequested;
    this.onActionApplied = onActionApplied;
  }

  void updateActionPanel(VBox actionPanel, String playerId) {
    actionPanel.getChildren().clear();

    if (!isActionInputReady()) {
      return;
    }

    String pending = session.pendingPlayerId();
    if (!playerId.equals(pending)) {
      showAiThinkingIfApplicable(actionPanel, pending);
      return;
    }

    List<String> actions = session.allowedActions();
    if (actions == null || actions.isEmpty()) {
      return;
    }

    Map<String, Object> inputsMeta = session.pendingActionInputs();
    ActionCategories categories = categorizeActions(actions, inputsMeta);

    addPlainButtonColumn(actionPanel, categories.plain(), inputsMeta, playerId);
    addChipPanels(actionPanel, categories.chip(), inputsMeta);
  }

  private boolean isActionInputReady() {
    if (!session.hasRenderableState()) {
      return false;
    }
    return session.isAwaitingInput();
  }

  private void showAiThinkingIfApplicable(VBox actionPanel, String pendingId) {
    if (pendingId == null) {
      return;
    }
    PlayerState ps = session.gameState().players().get(pendingId);
    if (ps != null && AIPlayerHandler.isAIPlayer(ps.type())) {
      showAiThinking(actionPanel);
    }
  }

  private ActionCategories categorizeActions(
      List<String> actions, Map<String, Object> inputsMeta) {
    List<String> plain = new ArrayList<>();
    List<String> chip = new ArrayList<>();
    for (String action : actions) {
      List<Map<String, Object>> inputs = resolveInputsFor(inputsMeta, action);
      if (inputs != null && ChipBettingPanel.hasNumberInput(inputs)) {
        chip.add(action);
      } else {
        plain.add(action);
      }
    }
    return new ActionCategories(plain, chip);
  }

  private record ActionCategories(List<String> plain, List<String> chip) {}

  private void addPlainButtonColumn(
      VBox actionPanel,
      List<String> actions,
      Map<String, Object> inputsMeta,
      String playerId) {
    if (actions.isEmpty()) {
      return;
    }
    double colW = ChipBettingPanel.ACTION_COLUMN_WIDTH_PX;
    VBox column = buildFixedWidthVBox(colW, PLAIN_ACTION_COLUMN_VGAP);

    for (String actionName : actions) {
      column.getChildren().add(
          buildActionButton(actionName, resolveInputsFor(inputsMeta, actionName), colW));
    }
    if (session instanceof AuthoredGameEngine engine && !isEndOfHandActions(actions)) {
      column.getChildren().add(createAskAIButton(engine, playerId, colW));
    }
    actionPanel.getChildren().add(column);
  }

  private static VBox buildFixedWidthVBox(double width, double spacing) {
    VBox box = new VBox(spacing);
    box.setAlignment(Pos.TOP_CENTER);
    box.setFillWidth(true);
    box.setMinWidth(width);
    box.setPrefWidth(width);
    box.setMaxWidth(width);
    return box;
  }

  private Button buildActionButton(
      String actionName, List<Map<String, Object>> inputs, double colW) {
    Button btn = new Button(actionLabelFormatter.apply(actionName));
    btn.getStyleClass().addAll("action-btn", "btn-active");
    btn.setMinWidth(colW);
    btn.setPrefWidth(colW);
    btn.setMaxWidth(colW);
    btn.setMinHeight(ACTION_BUTTON_MIN_HEIGHT);
    btn.setOnAction(e -> handleActionClick(actionName, inputs));
    return btn;
  }

  private void handleActionClick(String actionName, List<Map<String, Object>> inputs) {
    if ("exit".equals(actionName)) {
      onExitRequested.run();
      return;
    }
    if (inputs != null) {
      actionWithDialogsHandler.accept(actionName, inputs);
    } else {
      session.handleAction(actionName, null);
      onActionApplied.run();
    }
  }

  private void addChipPanels(
      VBox actionPanel, List<String> chipActions, Map<String, Object> inputsMeta) {
    for (String actionName : chipActions) {
      List<Map<String, Object>> inputs = resolveInputsFor(inputsMeta, actionName);
      Node panel = ChipBettingPanel.build(
          session, chipBetting, uiText, primaryStage,
          actionName, inputs, actionLabelFormatter::apply, onActionApplied);
      VBox.setMargin(panel, new Insets(CHIP_PANEL_TOP_MARGIN, 0, 0, 0));
      actionPanel.getChildren().add(panel);
    }
  }

  private void showAiThinking(VBox actionPanel) {
    ProgressIndicator indicator = new ProgressIndicator();
    indicator.setPrefSize(AI_INDICATOR_SIZE, AI_INDICATOR_SIZE);
    Label label = new Label(uiText.getString("ai.thinking"));
    HBox row = new HBox(AI_THINKING_HGAP, indicator, label);
    row.setAlignment(Pos.CENTER);
    actionPanel.getChildren().add(row);
  }

  private Button createAskAIButton(AuthoredGameEngine engine, String playerId, double width) {
    Button btn = new Button(uiText.getString("game.askAi"));
    btn.getStyleClass().addAll("action-btn", "btn-active");
    btn.setMinWidth(width);
    btn.setPrefWidth(width);
    btn.setMaxWidth(width);
    btn.setMinHeight(ACTION_BUTTON_MIN_HEIGHT);
    btn.setDisable(llmAdviceCoordinator.isAdviceRequestInFlight());
    VBox.setMargin(btn, new Insets(ASK_AI_TOP_MARGIN, 0, 0, 0));
    btn.setOnAction(e -> llmAdviceCoordinator.requestAdvice(
        engine,
        playerId,
        btn,
        actionWithDialogsHandler,
        ignored -> onActionApplied.run()));
    return btn;
  }

  private static boolean isEndOfHandActions(List<String> actions) {
    return actions.stream().anyMatch(a -> "playAgain".equals(a) || "exit".equals(a));
  }

  @SuppressWarnings("unchecked")
  private static List<Map<String, Object>> resolveInputsFor(Map<String, Object> meta, String action) {
    if (meta == null || !meta.containsKey(action)) {
      return null;
    }
    return (List<Map<String, Object>>) meta.get(action);
  }
}
