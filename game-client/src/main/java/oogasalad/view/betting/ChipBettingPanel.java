package oogasalad.view.betting;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Function;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import oogasalad.model.betting.ChipBettingState;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;

/**
 * JavaFX UI for authored-game actions that use a {@code number} input: chip tray, pending/felt
 * display, and submit to the engine. Pending (pre-submit) stack chips are clickable to remove that
 * chip from the bet.
 *
 * @author Andrew Li
 */
public final class ChipBettingPanel {

  /** Body width inside the action rail; keep plain action buttons in SceneManager aligned to this. */
  public static final double ACTION_COLUMN_WIDTH_PX = 350;

  /**
   * Sentinel returned by {@link #resolveNumericMeta} when an {@code actionInputs} entry omits
   * its {@code max}. Interpreted as "no upper bound"; player balance / chip inventory still cap
   * practical bet totals.
   */
  public static final int NO_MAX = Integer.MAX_VALUE;

  private static final double PANEL_COLUMN_WIDTH = ACTION_COLUMN_WIDTH_PX;

  private static final double CHIP_FLOW_HGAP = 6;
  private static final double CHIP_FLOW_VGAP = 4;
  private static final double CHIP_FLOW_WRAP = PANEL_COLUMN_WIDTH;

  private ChipBettingPanel() {}

  /** @return true if {@code inputs} contains a {@code number}-typed field */
  public static boolean hasNumberInput(List<Map<String, Object>> inputs) {
    return findFirstNumberInput(inputs) != null;
  }

  /**
   * Builds the inline betting panel for a number action.
   *
   * @param formatActionLabel turns engine action names into button labels (e.g. camelCase → words)
   */
  public static VBox build(
      GameplaySession session,
      ChipBettingState chipBetting,
      ResourceBundle uiText,
      Stage primaryStage,
      String actionName,
      List<Map<String, Object>> inputs,
      Function<String, String> formatActionLabel) {
    return build(
        session,
        chipBetting,
        uiText,
        primaryStage,
        actionName,
        inputs,
        formatActionLabel,
        null);
  }

  /**
   * @param afterSuccessfulSubmit optional callback after a valid bet is submitted to the engine
   */
  public static VBox build(
      GameplaySession session,
      ChipBettingState chipBetting,
      ResourceBundle uiText,
      Stage primaryStage,
      String actionName,
      List<Map<String, Object>> inputs,
      Function<String, String> formatActionLabel,
      Runnable afterSuccessfulSubmit) {

    Map<String, Object> numberInput = Objects.requireNonNull(findFirstNumberInput(inputs));

    String inputName = String.valueOf(numberInput.get("name"));
    int minResolved =
        resolveNumericMeta(session.expressionEvaluator(), numberInput.get("min"), 1);
    int maxResolved =
        resolveNumericMeta(session.expressionEvaluator(), numberInput.get("max"), NO_MAX);
    if ("raise".equalsIgnoreCase(actionName)) {
      minResolved = Math.max(minResolved, minimumRaiseToTotal(session.gameState()));
    }
    if (minResolved > maxResolved) {
      maxResolved = minResolved;
    }
    final int minVal = minResolved;
    final int maxVal = maxResolved;

    Label betAmountLabel = new Label(String.valueOf(chipBetting.getChipCurrentBet()));
    betAmountLabel.getStyleClass().add("bet-label");
    betAmountLabel.setId("bet-amount-label");

    Label chipBreakdownLabel = new Label(ChipBettingFormatter.formatChipBreakdown(chipBetting, uiText));
    chipBreakdownLabel.getStyleClass().add("chip-count-label");
    chipBreakdownLabel.setWrapText(true);

    Label inventoryLabel = new Label(ChipBettingFormatter.formatInventoryLabel(chipBetting, uiText));
    inventoryLabel.getStyleClass().add("chip-count-label");
    inventoryLabel.setWrapText(true);

    FlowPane pendingChipsPane = createChipFlowPane();

    Label feltLabel = new Label(uiText.getString("action.onFelt"));
    feltLabel.getStyleClass().add("bet-label");
    Label feltAmountLabel = new Label(
        String.valueOf(
            chipBetting.hasNonZeroFeltTotal()
                ? ChipBettingFormatter.formatFeltAmount(chipBetting)
                : "0"));
    feltAmountLabel.getStyleClass().add("bet-label");
    FlowPane feltChipsPane = createChipFlowPane();
    renderFeltChips(chipBetting, feltChipsPane);

    final Runnable[] fullRefresh = new Runnable[1];

    List<Integer> denoms = ChipBettingState.DEFAULT_CHIP_DENOMINATIONS;
    List<Button> chipButtons = new ArrayList<>();

    HBox chipRowTop = chipTrayRow();
    HBox chipRowBottom = chipTrayRow();

    for (int i = 0; i < denoms.size(); i++) {
      int denomination = denoms.get(i);
      int remaining = chipBetting.remainingInTray(denomination);
      Button chipBtn = new Button(denomination + "\nx" + remaining);
      chipBtn.getStyleClass().addAll("chip-btn", ChipStyleResolver.chipToneClassForValue(denomination));
      chipBtn.setMaxWidth((PANEL_COLUMN_WIDTH - 6) / 2.0);
      chipBtn.setDisable(remaining <= 0 || chipBetting.getChipCurrentBet() + denomination > maxVal);
      chipBtn.setOnAction(e -> {
        if (chipBetting.getChipCurrentBet() + denomination > maxVal
            || !chipBetting.hasAvailableChip(denomination)) {
          return;
        }
        chipBetting.addPendingChip(denomination);
        fullRefresh[0].run();
        if (!pendingChipsPane.getChildren().isEmpty()) {
          ChipBetAnimations.animatePlacedChip(
              (Label) pendingChipsPane.getChildren().get(
                  pendingChipsPane.getChildren().size() - 1));
          ChipBetAnimations.animateBetAmountPulse(betAmountLabel);
        }
      });
      chipButtons.add(chipBtn);
      if (i < 2) {
        chipRowTop.getChildren().add(chipBtn);
      } else {
        chipRowBottom.getChildren().add(chipBtn);
      }
    }

    VBox chipTray = new VBox(4, chipRowTop, chipRowBottom);
    chipTray.setAlignment(Pos.TOP_CENTER);
    chipTray.setMaxWidth(PANEL_COLUMN_WIDTH);

    Button undoBtn = new Button(uiText.getString("action.undoChip"));
    undoBtn.getStyleClass().addAll("action-btn", "btn-undo-chip");
    undoBtn.setDisable(chipBetting.isPendingSelectionEmpty());
    undoBtn.setOnAction(e -> {
      if (!chipBetting.isPendingSelectionEmpty()) {
        chipBetting.undoLastPending();
        fullRefresh[0].run();
      }
    });

    Button clearBtn = new Button(uiText.getString("action.clearBet"));
    clearBtn.getStyleClass().addAll("action-btn", "btn-clear-bet");
    clearBtn.setDisable(chipBetting.isPendingSelectionEmpty());
    clearBtn.setOnAction(e -> {
      chipBetting.clearPendingChipSelection();
      fullRefresh[0].run();
    });

    Button exchangeBtn = new Button(uiText.getString("action.exchangeChips"));
    exchangeBtn.getStyleClass().addAll("action-btn", "btn-exchange-chips");
    exchangeBtn.setDisable(!chipBetting.isPendingSelectionEmpty());
    exchangeBtn.setOnAction(e -> {
      ChipExchangeDialog.show(primaryStage, chipBetting, uiText);
      fullRefresh[0].run();
    });

    fullRefresh[0] =
        () -> {
      betAmountLabel.setText(String.valueOf(chipBetting.getChipCurrentBet()));
      chipBreakdownLabel.setText(ChipBettingFormatter.formatChipBreakdown(chipBetting, uiText));
      inventoryLabel.setText(ChipBettingFormatter.formatInventoryLabel(chipBetting, uiText));
      renderPendingChips(chipBetting, pendingChipsPane, fullRefresh[0], uiText);
      undoBtn.setDisable(chipBetting.isPendingSelectionEmpty());
      clearBtn.setDisable(chipBetting.isPendingSelectionEmpty());
      exchangeBtn.setDisable(!chipBetting.isPendingSelectionEmpty());
      updateChipTrayButtons(chipBetting, chipButtons, maxVal);
    };
    fullRefresh[0].run();

    Button submitBtn = new Button(formatActionLabel.apply(actionName));
    submitBtn.getStyleClass().addAll("action-btn", "btn-place-bet");
    expandHorizontally(submitBtn);
    submitBtn.setOnAction(e -> {
      if (chipBetting.getChipCurrentBet() < minVal || chipBetting.getChipCurrentBet() > maxVal) {
        ChipBetAnimations.triggerBetErrorAnimation(betAmountLabel);
        return;
      }
      int betAmount = chipBetting.commitPendingToFeltAndClear();
      session.handleAction(actionName, Map.of(inputName, betAmount));
      if (afterSuccessfulSubmit != null) {
        afterSuccessfulSubmit.run();
      }
    });

    Label yourBetLabel = new Label(uiText.getString("action.yourBet"));
    yourBetLabel.getStyleClass().add("bet-label");
    HBox betSummaryRow = new HBox(8, yourBetLabel, betAmountLabel);
    betSummaryRow.setAlignment(Pos.CENTER_LEFT);
    betSummaryRow.setMaxWidth(PANEL_COLUMN_WIDTH);

    expandHorizontally(undoBtn);
    expandHorizontally(clearBtn);
    expandHorizontally(exchangeBtn);

    HBox controlRowTop = panelWidthHBox(6, undoBtn, clearBtn, exchangeBtn);
    HBox controlRowBottom = panelWidthHBox(0, submitBtn);

    VBox headerBlock =
        new VBox(6, betSummaryRow, controlRowTop, controlRowBottom);
    headerBlock.setAlignment(Pos.TOP_CENTER);
    headerBlock.setMaxWidth(PANEL_COLUMN_WIDTH);

    HBox feltHeaderRow = new HBox(8, feltLabel, feltAmountLabel);
    feltHeaderRow.setAlignment(Pos.CENTER_LEFT);
    feltHeaderRow.setMaxWidth(PANEL_COLUMN_WIDTH);

    inventoryLabel.setMaxWidth(PANEL_COLUMN_WIDTH);
    chipBreakdownLabel.setMaxWidth(PANEL_COLUMN_WIDTH);
    pendingChipsPane.setMaxWidth(PANEL_COLUMN_WIDTH);
    feltChipsPane.setMaxWidth(PANEL_COLUMN_WIDTH);

    VBox container =
        new VBox(
            4,
            inventoryLabel,
            headerBlock,
            chipTray,
            chipBreakdownLabel,
            pendingChipsPane,
            feltHeaderRow,
            feltChipsPane);
    container.setAlignment(Pos.TOP_CENTER);
    container.setMaxWidth(PANEL_COLUMN_WIDTH);
    return container;
  }

  private static Map<String, Object> findFirstNumberInput(List<Map<String, Object>> inputs) {
    for (Map<String, Object> input : inputs) {
      if ("number".equals(String.valueOf(input.get("type")))) {
        return input;
      }
    }
    return null;
  }

  private static FlowPane createChipFlowPane() {
    FlowPane pane = new FlowPane(CHIP_FLOW_HGAP, CHIP_FLOW_VGAP);
    pane.getStyleClass().add("placed-chip-area");
    pane.setAlignment(Pos.CENTER_LEFT);
    pane.setPrefWrapLength(CHIP_FLOW_WRAP);
    return pane;
  }

  /** Builds an empty {@link HBox} sized to the action-rail column for chip-tray button rows. */
  private static HBox chipTrayRow() {
    HBox row = new HBox(6);
    row.setAlignment(Pos.CENTER);
    row.setMaxWidth(PANEL_COLUMN_WIDTH);
    row.setPrefWidth(PANEL_COLUMN_WIDTH);
    row.getStyleClass().add("chip-tray");
    return row;
  }

  /** Builds an action-rail-width {@link HBox} (centered, fixed at {@link #PANEL_COLUMN_WIDTH}). */
  private static HBox panelWidthHBox(double spacing, Node... children) {
    HBox row = new HBox(spacing, children);
    row.setAlignment(Pos.CENTER);
    row.setMaxWidth(PANEL_COLUMN_WIDTH);
    row.setPrefWidth(PANEL_COLUMN_WIDTH);
    return row;
  }

  /** Lets a button consume all remaining horizontal space inside its parent {@link HBox}. */
  private static void expandHorizontally(Button btn) {
    btn.setMaxWidth(Double.MAX_VALUE);
    HBox.setHgrow(btn, Priority.ALWAYS);
  }

  private static void updateChipTrayButtons(
      ChipBettingState chipBetting, List<Button> chipButtons, int maxVal) {
    List<Integer> denoms = ChipBettingState.DEFAULT_CHIP_DENOMINATIONS;
    for (int idx = 0; idx < denoms.size() && idx < chipButtons.size(); idx++) {
      int denomination = denoms.get(idx);
      Button btn = chipButtons.get(idx);
      int remaining = chipBetting.remainingInTray(denomination);
      btn.setText(denomination + "\nx" + remaining);
      btn.setDisable(remaining <= 0 || chipBetting.getChipCurrentBet() + denomination > maxVal);
    }
  }

  private static void renderPendingChips(
      ChipBettingState chipBetting,
      FlowPane pane,
      Runnable fullRefresh,
      ResourceBundle uiText) {
    pane.getChildren().clear();
    List<Integer> history = chipBetting.selectedChipHistory();
    int startIndex = Math.max(0, history.size() - ChipBettingState.MAX_VISIBLE_CHIPS);
    for (int i = startIndex; i < history.size(); i++) {
      int globalIndex = i;
      int denomination = history.get(i);
      Label chip = createPlacedChip(denomination);
      chip.setCursor(Cursor.HAND);
      if (uiText != null && uiText.containsKey("action.pendingChipClickToRemove")) {
        chip.setTooltip(new Tooltip(uiText.getString("action.pendingChipClickToRemove")));
      }
      chip.setOnMouseClicked(
          e -> {
            if (e.getButton() != MouseButton.PRIMARY) {
              return;
            }
            chipBetting.removePendingAt(globalIndex);
            fullRefresh.run();
            e.consume();
          });
      pane.getChildren().add(chip);
    }
  }

  private static void renderFeltChips(ChipBettingState chipBetting, FlowPane pane) {
    pane.getChildren().clear();
    int rendered = 0;
    for (int denomination : ChipBettingState.DEFAULT_CHIP_DENOMINATIONS) {
      int count = chipBetting.getFeltCount(denomination);
      for (int i = 0; i < count && rendered < ChipBettingState.MAX_VISIBLE_CHIPS; i++) {
        pane.getChildren().add(createPlacedChip(denomination));
        rendered++;
      }
    }
  }

  private static Label createPlacedChip(int denomination) {
    Label chip = new Label(String.valueOf(denomination));
    chip.getStyleClass().addAll("placed-chip", ChipStyleResolver.chipToneClassForValue(denomination));
    return chip;
  }

  /**
   * Smallest legal "raise to" total: one big blind to open, or current table bet plus one big
   * blind when facing a bet (standard NLHE: at least one BB increment; not full re-raise sizing).
   */
  private static int minimumRaiseToTotal(GameState state) {
    int bb = paramAsPositiveInt(state, "bigBlind", 1);
    int tableBet = variableAsNonNegativeInt(state, "tableBet");
    if (tableBet <= 0) {
      return bb;
    }
    return tableBet + bb;
  }

  private static int paramAsPositiveInt(GameState state, String key, int fallback) {
    Object raw = state.getParam(key);
    if (raw instanceof Number n) {
      return Math.max(1, n.intValue());
    }
    if (raw instanceof String s) {
      try {
        return Math.max(1, (int) Double.parseDouble(s.trim()));
      } catch (NumberFormatException e) {
        return fallback;
      }
    }
    return fallback;
  }

  private static int variableAsNonNegativeInt(GameState state, String key) {
    Object raw = state.getVariable(key);
    if (raw instanceof Number n) {
      return Math.max(0, n.intValue());
    }
    if (raw instanceof String s) {
      try {
        return Math.max(0, (int) Double.parseDouble(s.trim()));
      } catch (NumberFormatException e) {
        return 0;
      }
    }
    return 0;
  }

  /** Resolves {@code min}/{@code max} from JSON: number, numeric string, or {@code $}-interpolated. */
  public static int resolveNumericMeta(ExpressionEvaluator evaluator, Object raw, int fallback) {
    if (raw == null) {
      return fallback;
    }
    if (raw instanceof Number n) {
      return n.intValue();
    }
    if (raw instanceof String s) {
      String t = s.trim();
      if (t.isEmpty()) {
        return fallback;
      }
      if (t.contains("$")) {
        t = evaluator.interpolate(t).trim();
      }
      try {
        return (int) Double.parseDouble(t);
      } catch (NumberFormatException e) {
        try {
          return (int) evaluator.evaluateNumber(s.trim());
        } catch (RuntimeException e2) {
          return fallback;
        }
      }
    }
    return fallback;
  }
}
