package oogasalad.app.betting;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Function;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import oogasalad.model.engine.AuthoredGameEngine;

/**
 * JavaFX UI for authored-game actions that use a {@code number} input: chip tray, pending/felt
 * display, and submit to the engine.
 *
 * @author andrewli
 */
public final class ChipBettingPanel {

  private static final double CHIP_FLOW_HGAP = 10;
  private static final double CHIP_FLOW_VGAP = 6;
  private static final double CHIP_FLOW_WRAP = 450;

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
      AuthoredGameEngine engine,
      ChipBettingModel chipBetting,
      ResourceBundle uiText,
      Stage primaryStage,
      String actionName,
      List<Map<String, Object>> inputs,
      Function<String, String> formatActionLabel) {

    Map<String, Object> numberInput = Objects.requireNonNull(findFirstNumberInput(inputs));

    String inputName = String.valueOf(numberInput.get("name"));
    int minVal = toInt(numberInput.get("min"), 1);
    int maxVal = toInt(numberInput.get("max"), 1000);

    Label betAmountLabel = new Label(String.valueOf(chipBetting.getChipCurrentBet()));
    betAmountLabel.getStyleClass().add("bet-label");
    betAmountLabel.setId("bet-amount-label");

    Label chipBreakdownLabel = new Label(chipBetting.formatChipBreakdown(uiText));
    chipBreakdownLabel.getStyleClass().add("chip-count-label");

    Label inventoryLabel = new Label(chipBetting.formatInventoryLabel(uiText));
    inventoryLabel.getStyleClass().add("chip-count-label");

    FlowPane pendingChipsPane = createChipFlowPane();
    renderPendingChips(chipBetting, pendingChipsPane);

    Label feltLabel = new Label(uiText.getString("action.onFelt"));
    feltLabel.getStyleClass().add("bet-label");
    Label feltAmountLabel = new Label(
        String.valueOf(chipBetting.hasNonZeroFeltTotal() ? chipBetting.formatFeltAmount() : "0"));
    feltAmountLabel.getStyleClass().add("bet-label");
    FlowPane feltChipsPane = createChipFlowPane();
    renderFeltChips(chipBetting, feltChipsPane);

    Runnable refreshAll = () -> {
      betAmountLabel.setText(String.valueOf(chipBetting.getChipCurrentBet()));
      chipBreakdownLabel.setText(chipBetting.formatChipBreakdown(uiText));
      inventoryLabel.setText(chipBetting.formatInventoryLabel(uiText));
      renderPendingChips(chipBetting, pendingChipsPane);
    };

    HBox chipTray = new HBox(10);
    chipTray.setAlignment(Pos.CENTER_LEFT);
    chipTray.getStyleClass().add("chip-tray");

    for (int denomination : ChipBettingModel.DEFAULT_CHIP_DENOMINATIONS) {
      int remaining = chipBetting.remainingInTray(denomination);
      Button chipBtn = new Button(denomination + "\nx" + remaining);
      chipBtn.getStyleClass().add("chip-btn");
      chipBtn.setStyle(ChipBettingModel.chipStyleForValue(denomination));
      chipBtn.setDisable(remaining <= 0 || chipBetting.getChipCurrentBet() + denomination > maxVal);
      chipBtn.setOnAction(e -> {
        if (chipBetting.getChipCurrentBet() + denomination > maxVal
            || !chipBetting.hasAvailableChip(denomination)) {
          return;
        }
        chipBetting.addPendingChip(denomination);
        refreshAll.run();
        if (!pendingChipsPane.getChildren().isEmpty()) {
          ChipBetAnimations.animatePlacedChip(
              (Label) pendingChipsPane.getChildren().get(
                  pendingChipsPane.getChildren().size() - 1));
          ChipBetAnimations.animateBetAmountPulse(betAmountLabel);
        }
        updateChipTrayButtons(chipBetting, chipTray, maxVal);
      });
      chipTray.getChildren().add(chipBtn);
    }

    Button undoBtn = new Button(uiText.getString("action.undoChip"));
    undoBtn.getStyleClass().addAll("action-btn", "btn-undo-chip");
    undoBtn.setDisable(chipBetting.isPendingSelectionEmpty());
    undoBtn.setOnAction(e -> {
      if (!chipBetting.isPendingSelectionEmpty()) {
        chipBetting.undoLastPending();
        refreshAll.run();
        updateChipTrayButtons(chipBetting, chipTray, maxVal);
        undoBtn.setDisable(chipBetting.isPendingSelectionEmpty());
      }
    });

    Button clearBtn = new Button(uiText.getString("action.clearBet"));
    clearBtn.getStyleClass().addAll("action-btn", "btn-clear-bet");
    clearBtn.setDisable(chipBetting.isPendingSelectionEmpty());
    clearBtn.setOnAction(e -> {
      chipBetting.clearPendingChipSelection();
      refreshAll.run();
      updateChipTrayButtons(chipBetting, chipTray, maxVal);
      undoBtn.setDisable(true);
      clearBtn.setDisable(true);
    });

    Button exchangeBtn = new Button(uiText.getString("action.exchangeChips"));
    exchangeBtn.getStyleClass().addAll("action-btn", "btn-exchange-chips");
    exchangeBtn.setDisable(!chipBetting.isPendingSelectionEmpty());
    exchangeBtn.setOnAction(e -> {
      ChipExchangeDialog.show(primaryStage, chipBetting, uiText);
      refreshAll.run();
      updateChipTrayButtons(chipBetting, chipTray, maxVal);
    });

    Button submitBtn = new Button(formatActionLabel.apply(actionName));
    submitBtn.getStyleClass().addAll("action-btn", "btn-place-bet");
    submitBtn.setOnAction(e -> {
      if (chipBetting.getChipCurrentBet() < minVal || chipBetting.getChipCurrentBet() > maxVal) {
        ChipBetAnimations.triggerBetErrorAnimation(betAmountLabel);
        return;
      }
      int betAmount = chipBetting.commitPendingToFeltAndClear();
      engine.handleAction(actionName, Map.of(inputName, betAmount));
    });

    Label yourBetLabel = new Label(uiText.getString("action.yourBet"));
    yourBetLabel.getStyleClass().add("bet-label");
    HBox headerRow = new HBox(10, yourBetLabel, betAmountLabel, undoBtn, clearBtn,
        exchangeBtn, submitBtn);
    headerRow.setAlignment(Pos.CENTER_LEFT);

    HBox feltHeaderRow = new HBox(10, feltLabel, feltAmountLabel);
    feltHeaderRow.setAlignment(Pos.CENTER_LEFT);

    VBox container = new VBox(8, inventoryLabel, headerRow, chipTray, chipBreakdownLabel,
        pendingChipsPane, feltHeaderRow, feltChipsPane);
    container.setAlignment(Pos.CENTER_LEFT);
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

  private static void updateChipTrayButtons(
      ChipBettingModel chipBetting, HBox chipTray, int maxVal) {
    int idx = 0;
    for (int denomination : ChipBettingModel.DEFAULT_CHIP_DENOMINATIONS) {
      if (idx >= chipTray.getChildren().size()) {
        break;
      }
      Button btn = (Button) chipTray.getChildren().get(idx);
      int remaining = chipBetting.remainingInTray(denomination);
      btn.setText(denomination + "\nx" + remaining);
      btn.setDisable(remaining <= 0 || chipBetting.getChipCurrentBet() + denomination > maxVal);
      idx++;
    }
  }

  private static void renderPendingChips(ChipBettingModel chipBetting, FlowPane pane) {
    pane.getChildren().clear();
    List<Integer> history = chipBetting.selectedChipHistory();
    int startIndex = Math.max(0, history.size() - ChipBettingModel.MAX_VISIBLE_CHIPS);
    for (int i = startIndex; i < history.size(); i++) {
      Label chip = createPlacedChip(history.get(i));
      pane.getChildren().add(chip);
    }
  }

  private static void renderFeltChips(ChipBettingModel chipBetting, FlowPane pane) {
    pane.getChildren().clear();
    int rendered = 0;
    for (int denomination : ChipBettingModel.DEFAULT_CHIP_DENOMINATIONS) {
      int count = chipBetting.getFeltCount(denomination);
      for (int i = 0; i < count && rendered < ChipBettingModel.MAX_VISIBLE_CHIPS; i++) {
        pane.getChildren().add(createPlacedChip(denomination));
        rendered++;
      }
    }
  }

  private static Label createPlacedChip(int denomination) {
    Label chip = new Label(String.valueOf(denomination));
    chip.getStyleClass().add("placed-chip");
    chip.setStyle(ChipBettingModel.chipStyleForValue(denomination));
    return chip;
  }

  private static int toInt(Object value, int fallback) {
    if (value instanceof Number n) {
      return n.intValue();
    }
    if (value instanceof String s) {
      try {
        return Integer.parseInt(s);
      } catch (NumberFormatException e) {
        return fallback;
      }
    }
    return fallback;
  }
}
