package oogasalad.view.authoring;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.ResourceBundle;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.Node;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import oogasalad.view.betting.ChipBettingPanel;
import oogasalad.model.betting.ChipBettingState;
import oogasalad.model.ai.AIPlayerHandler;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.authoring.profile.TableLayout;
import oogasalad.model.config.GameValidator;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.model.interpreter.CardFilterEvaluator;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.view.ViewConstants;
import oogasalad.view.authoring.tutorial.AuthoringTutorial;
import oogasalad.view.board.AuthoredTableView;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Docked live preview for authoring: stepped interpreter, table view, and action rail aligned with
 * full play mode (without LLM advice).
 *
 * @author Lydia Jung
 */
public final class LivePreviewPanel extends BorderPane {

  private static final Logger LOG = LogManager.getLogger(LivePreviewPanel.class);
  private static final int OUTER_PADDING = 8;
  private static final int PREVIEW_TOP_BAR_HGAP = 10;
  private static final int PREVIEW_TOP_BAR_PAD_BOTTOM = 8;
  private static final int ACTION_PANEL_VGAP = 8;
  private static final int BOTTOM_VBOX_VGAP = 6;
  private static final int ACTION_PANEL_TOP_PAD = 4;
  private static final int BOTTOM_OUTSIDE_MARGIN = 8;
  private static final int TURN_INDICATOR_SIZE = 28;
  private static final int ACTION_BUTTON_MIN_HEIGHT = 36;
  private static final int AI_THINKING_ROW_HGAP = 10;
  private static final int ACTION_BUTTON_COLUMN_VGAP = 8;

  private final Stage primaryStage;
  private final ResourceBundle uiText;
  private final Supplier<GameDefinition> definitionSupplier;
  private final Supplier<Path> layoutHintSupplier;
  private final BiConsumer<GameDefinition, Path> onQuickPlay;

  private final ChipBettingState chipBetting = new ChipBettingState();
  private final VBox actionPanel = new VBox(ACTION_PANEL_VGAP);
  private final Label statusLabel = new Label();
  private final Label phaseHintLabel = new Label();
  private final ScrollPane tableScroll = new ScrollPane();

  private AuthoredGameEngine engine;
  private Pane tableView;
  private String playerName;

  public LivePreviewPanel(
      Stage primaryStage,
      ResourceBundle uiText,
      Supplier<GameDefinition> definitionSupplier,
      Supplier<Path> layoutHintSupplier,
      BiConsumer<GameDefinition, Path> onQuickPlay) {
    this.primaryStage = Objects.requireNonNull(primaryStage, "primaryStage");
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.definitionSupplier = Objects.requireNonNull(definitionSupplier, "definitionSupplier");
    this.layoutHintSupplier = Objects.requireNonNull(layoutHintSupplier, "layoutHintSupplier");
    this.onQuickPlay = Objects.requireNonNull(onQuickPlay, "onQuickPlay");

    getStyleClass().add("authoring-live-preview");
    setPadding(new Insets(OUTER_PADDING));

    Button resetBtn = new Button("Reset");
    resetBtn.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");
    resetBtn.setOnAction(e -> rebuildFromEditor());
    AuthoringTutorial.register(resetBtn, "authoring.tutorial.preview.reset");

    Button nextBtn = new Button("Next step");
    nextBtn.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");
    nextBtn.setOnAction(e -> stepPreview());
    AuthoringTutorial.register(nextBtn, "authoring.tutorial.preview.nextStep");

    Button quickBtn = new Button("Quick play");
    quickBtn.getStyleClass().addAll("action-btn", "btn-active", "authoring-toolbar-btn");
    quickBtn.setOnAction(e -> runQuickPlay());
    AuthoringTutorial.register(quickBtn, "authoring.tutorial.preview.quickPlay");

    HBox bar = new HBox(PREVIEW_TOP_BAR_HGAP, resetBtn, nextBtn, quickBtn);
    bar.setAlignment(Pos.CENTER_LEFT);
    bar.setPadding(new Insets(0, 0, PREVIEW_TOP_BAR_PAD_BOTTOM, 0));

    statusLabel.setWrapText(true);
    statusLabel.setVisible(false);
    statusLabel.getStyleClass().add("authoring-validation-strip");
    AuthoringTutorial.register(statusLabel, "authoring.tutorial.preview.status");
    phaseHintLabel.getStyleClass().add("authoring-validation-strip");
    AuthoringTutorial.register(phaseHintLabel, "authoring.tutorial.preview.phaseHint");

    actionPanel.setAlignment(Pos.TOP_CENTER);
    actionPanel.setFillWidth(true);
    actionPanel.setPadding(new Insets(ACTION_PANEL_TOP_PAD, 0, 0, 0));
    actionPanel.getStyleClass().add("action-panel");

    VBox bottom = new VBox(BOTTOM_VBOX_VGAP, phaseHintLabel, actionPanel, statusLabel);
    bottom.getStyleClass().add("authoring-live-preview-actions");

    tableScroll.setMinSize(0, 0);
    tableScroll.setFitToWidth(true);
    tableScroll.setFitToHeight(false);
    tableScroll.setPannable(true);
    tableScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
    tableScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
    tableScroll.getStyleClass().add("authoring-live-preview-scroll");
    Label previewWait = new Label("Preview loads after validation passes.");
    AuthoringTutorial.register(previewWait, "authoring.tutorial.preview.placeholder");
    tableScroll.setContent(previewWait);

    BorderPane previewBody = new BorderPane();
    previewBody.setTop(bar);
    previewBody.setCenter(tableScroll);
    previewBody.setBottom(bottom);
    BorderPane.setMargin(bottom, new Insets(BOTTOM_OUTSIDE_MARGIN, 0, 0, 0));
    setCenter(previewBody);
  }

  public void rebuildFromEditor() {
    GameDefinition def = definitionSupplier.get();
    List<String> issues = new GameValidator().validate(def);
    if (GameValidator.hasErrors(issues)) {
      statusLabel.setText(String.join("\n", issues));
      statusLabel.setVisible(true);
      Label fixLabel = new Label("Fix errors to run preview.");
      AuthoringTutorial.register(fixLabel, "authoring.tutorial.preview.errorPlaceholder");
      tableScroll.setContent(fixLabel);
      actionPanel.getChildren().clear();
      engine = null;
      tableView = null;
      phaseHintLabel.setText("");
      return;
    }
    statusLabel.setVisible(false);
    statusLabel.setText("");
    chipBetting.reset();
    playerName = uiText.getString("player.you");
    engine = new AuthoredGameEngine(def, List.of(playerName), new Random());
    engine.interpreter().setSingleStepMode(true);
    engine.setPreviewPauseBetweenPhases(true);
    engine.setPreviewDisableAiAuto(true);
    engine.setPhaseTransitionScheduler((p, r) -> r.run());
    engine.setActionDelayScheduler(Runnable::run);
    engine.setAiDelayScheduler(Runnable::run);

    tableView = AuthoredTableView.forLayout(
        layoutFor(def), engine.gameState(), ViewConstants.CARD_WIDTH, uiText, playerName);
    tableScroll.setContent(tableView);

    engine.addStateListener(
        gs ->
            Platform.runLater(
                () -> {
                  syncChipBettingFromState(gs);
                  refreshTable(gs);
                  updateActionPanel();
                  updatePhaseHint();
                }));
    try {
      engine.start();
    } catch (RuntimeException ex) {
      LOG.warn("Preview start failed", ex);
      statusLabel.setText(ex.getMessage() != null ? ex.getMessage() : ex.toString());
      statusLabel.setVisible(true);
      engine = null;
      return;
    }
    syncChipBettingFromState(engine.gameState());
    updateActionPanel();
    updatePhaseHint();
  }

  /**
   * Keeps the chip tray in sync with engine balance/current bet (same as full authored play in
   * {@link oogasalad.app.SceneManager}).
   */
  private void syncChipBettingFromState(GameState gs) {
    if (playerName == null) {
      return;
    }
    PlayerState ps = gs.player(playerName);
    if (ps != null) {
      chipBetting.updateChipState(ps.balance(), ps.currentBet());
    }
  }

  private void stepPreview() {
    if (engine == null) {
      return;
    }
    engine.previewStepOnce();
    syncChipBettingFromState(engine.gameState());
    updateActionPanel();
    updatePhaseHint();
  }

  private void runQuickPlay() {
    GameDefinition def = definitionSupplier.get();
    List<String> issues = new GameValidator().validate(def);
    if (GameValidator.hasErrors(issues)) {
      statusLabel.setText(String.join("\n", issues));
      statusLabel.setVisible(true);
      return;
    }
    Path hint = layoutHintSupplier.get();
    onQuickPlay.accept(def, hint);
  }

  private void updatePhaseHint() {
    if (engine == null) {
      phaseHintLabel.setText("");
      return;
    }
    if (engine.isPreviewAwaitingPhaseStart()) {
      String name = engine.previewUpcomingPhaseName();
      phaseHintLabel.setText(name != null ? "Next phase: " + name : "Next phase");
    } else {
      phaseHintLabel.setText("");
    }
  }

  private void refreshTable(GameState gs) {
    if (tableView instanceof AuthoredTableView atv) {
      atv.refresh(gs);
    }
  }

  private static TableLayout layoutFor(GameDefinition def) {
    GameMeta meta = def.meta();
    return meta != null ? meta.tableLayout() : TableLayout.ROWS;
  }

  private void updateActionPanel() {
    actionPanel.getChildren().clear();
    if (engine == null) {
      return;
    }
    if (!engine.isAwaitingInput()) {
      return;
    }
    String pending = engine.pendingPlayerId();
    if (!playerName.equals(pending)) {
      if (pending != null) {
        PlayerState ps = engine.gameState().players().get(pending);
        if (ps != null && AIPlayerHandler.isAIPlayer(ps.type())) {
          ProgressIndicator indicator = new ProgressIndicator();
          indicator.setPrefSize(TURN_INDICATOR_SIZE, TURN_INDICATOR_SIZE);
          Label label = new Label(uiText.getString("ai.thinking"));
          HBox row = new HBox(AI_THINKING_ROW_HGAP, indicator, label);
          row.setAlignment(Pos.CENTER);
          actionPanel.getChildren().add(row);
        }
      }
      return;
    }

    List<String> actions = engine.allowedActions();
    if (actions == null || actions.isEmpty()) {
      return;
    }

    Map<String, Object> inputsMeta = engine.pendingActionInputs();
    List<String> plainActions = new ArrayList<>();
    List<String> chipActions = new ArrayList<>();
    for (String actionName : actions) {
      List<Map<String, Object>> inputs = null;
      if (inputsMeta != null && inputsMeta.containsKey(actionName)) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> cast =
            (List<Map<String, Object>>) inputsMeta.get(actionName);
        inputs = cast;
      }
      if (inputs != null && ChipBettingPanel.hasNumberInput(inputs)) {
        chipActions.add(actionName);
      } else {
        plainActions.add(actionName);
      }
    }

    double colW = ChipBettingPanel.ACTION_COLUMN_WIDTH_PX;
    if (!plainActions.isEmpty()) {
      VBox buttonColumn = new VBox(ACTION_BUTTON_COLUMN_VGAP);
      buttonColumn.setAlignment(Pos.TOP_CENTER);
      buttonColumn.setFillWidth(true);
      buttonColumn.setMinWidth(colW);
      buttonColumn.setPrefWidth(colW);
      buttonColumn.setMaxWidth(colW);
      for (String actionName : plainActions) {
        List<Map<String, Object>> inputs = null;
        if (inputsMeta != null && inputsMeta.containsKey(actionName)) {
          @SuppressWarnings("unchecked")
          List<Map<String, Object>> cast =
              (List<Map<String, Object>>) inputsMeta.get(actionName);
          inputs = cast;
        }
        Button btn = new Button(formatActionLabel(actionName));
        btn.getStyleClass().addAll("action-btn", "btn-active");
        btn.setMinWidth(colW);
        btn.setPrefWidth(colW);
        btn.setMaxWidth(colW);
        btn.setMinHeight(ACTION_BUTTON_MIN_HEIGHT);
        List<Map<String, Object>> dialogInputs = inputs;
        btn.setOnAction(
            e -> {
              if (dialogInputs != null) {
                handleActionWithDialogs(actionName, dialogInputs);
              } else {
                engine.handleAction(actionName, null);
              }
            });
        buttonColumn.getChildren().add(btn);
      }
      actionPanel.getChildren().add(buttonColumn);
    }

    for (String actionName : chipActions) {
      @SuppressWarnings("unchecked")
      List<Map<String, Object>> inputs =
          (List<Map<String, Object>>) inputsMeta.get(actionName);
      Node chipPanel =
          ChipBettingPanel.build(
              engine,
              chipBetting,
              uiText,
              primaryStage,
              actionName,
              inputs,
              this::formatActionLabel);
      VBox.setMargin(chipPanel, new Insets(10, 0, 0, 0));
      actionPanel.getChildren().add(chipPanel);
    }
  }

  private void handleActionWithDialogs(
      String actionName, List<Map<String, Object>> inputs) {
    Map<String, Object> data = new HashMap<>();
    String title = formatActionLabel(actionName);
    for (Map<String, Object> inputDef : inputs) {
      String name = String.valueOf(inputDef.get("name"));
      String type = String.valueOf(inputDef.get("type"));
      String label = inputDef.containsKey("label") ? String.valueOf(inputDef.get("label")) : name;
      if ("card".equals(type)) {
        String zoneId = resolveZone(inputDef);
        String filter =
            inputDef.containsKey("filter") ? String.valueOf(inputDef.get("filter")) : null;
        Map<String, String> cardChoices = buildCardChoices(zoneId, filter);
        if (cardChoices.isEmpty()) {
          continue;
        }
        List<String> displayNames = new ArrayList<>(cardChoices.keySet());
        Optional<String> result = promptStringChoice(title, label, displayNames);
        if (result.isEmpty()) {
          return;
        }
        data.put(name, cardChoices.get(result.get()));
      } else {
        List<String> choices = resolveInputChoices(type);
        if (choices.isEmpty()) {
          continue;
        }
        Optional<String> result = promptStringChoice(title, label, choices);
        if (result.isEmpty()) {
          return;
        }
        data.put(name, result.get());
      }
    }
    engine.handleAction(actionName, data);
  }

  private Optional<String> promptStringChoice(String title, String header, List<String> choices) {
    ChoiceDialog<String> dialog = new ChoiceDialog<>(choices.getFirst(), choices);
    dialog.setTitle(title);
    dialog.setHeaderText(header);
    dialog.setContentText("Choose:");
    styleDialog(dialog);
    return dialog.showAndWait();
  }

  private String resolveZone(Map<String, Object> inputDef) {
    String zone = String.valueOf(inputDef.getOrDefault("zone", "hand"));
    String playerId = engine.pendingPlayerId();
    zone = zone.replace("$player.id", playerId);
    zone = zone.replace("$currentPlayer", playerId);
    return zone;
  }

  private Map<String, String> buildCardChoices(String zoneId, String filter) {
    Map<String, String> choices = new LinkedHashMap<>();
    if (!engine.gameState().hasZone(zoneId)) {
      return choices;
    }
    GameState gs = engine.gameState();
    ExpressionEvaluator eval = engine.evaluator();
    for (var ci : gs.zone(zoneId).cards()) {
      var template = gs.getCardTemplate(ci.cardTypeId());
      if (filter != null && template != null
          && !CardFilterEvaluator.matches(gs, eval, template, filter)) {
        continue;
      }
      String display = template != null ? template.name() : ci.cardTypeId();
      choices.put(display + " (" + ci.instanceId() + ")", ci.instanceId());
    }
    return choices;
  }

  private List<String> resolveInputChoices(String type) {
    return switch (type) {
      case "player" ->
          engine.gameState().turnOrder().stream()
              .filter(id -> !id.equals(engine.pendingPlayerId()))
              .toList();
      case "rank" ->
          engine.gameState().definition().cardTypes().values().stream()
              .map(ct -> ct.rank())
              .distinct()
              .toList();
      case "color" ->
          engine.gameState().definition().cardTypes().values().stream()
              .map(ct -> ct.suit())
              .filter(s -> !"Wild".equals(s))
              .distinct()
              .toList();
      default -> List.of();
    };
  }

  private void styleDialog(Dialog<?> dialog) {
    if (primaryStage.getScene() != null) {
      dialog.getDialogPane().getStylesheets().addAll(primaryStage.getScene().getStylesheets());
    }
  }

  private String formatActionLabel(String actionName) {
    if ("raise".equalsIgnoreCase(actionName)) {
      return uiText.getString("action.bet");
    }
    String camelKey = "action." + actionName;
    String lowerKey = "action." + actionName.toLowerCase(Locale.ROOT);
    if (uiText.containsKey(camelKey)) {
      return uiText.getString(camelKey);
    }
    if (uiText.containsKey(lowerKey)) {
      return uiText.getString(lowerKey);
    }
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < actionName.length(); i++) {
      char c = actionName.charAt(i);
      if (i == 0) {
        sb.append(Character.toUpperCase(c));
      } else if (Character.isUpperCase(c)) {
        sb.append(' ').append(c);
      } else {
        sb.append(c);
      }
    }
    return sb.toString();
  }

}
