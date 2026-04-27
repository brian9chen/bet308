package oogasalad.view.betting;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import oogasalad.model.betting.ChipBettingState;

/**
 * Modal UI to break large-denomination chips into smaller ones without changing total value.
 *
 * @author Andrew Li
 */
final class ChipExchangeDialog {

  private static final int DIALOG_WIDTH = 420;
  private static final int DIALOG_HEIGHT = 360;
  private static final int ROOT_V_GAP = 8;
  private static final int ROOT_PADDING = 12;
  private static final int TARGET_GRID_H_GAP = 10;
  private static final int TARGET_GRID_V_GAP = 6;
  private static final int ACTION_BUTTONS_H_GAP = 10;

  private ChipExchangeDialog() {}

  static void show(Stage owner, ChipBettingState model, ResourceBundle uiText) {
    if (!model.canOpenExchange()) {
      return;
    }

    Stage dialog = new Stage();
    dialog.initModality(Modality.APPLICATION_MODAL);
    dialog.initOwner(owner);
    dialog.setTitle(uiText.getString("action.exchangeWindowTitle"));

    VBox root = new VBox(ROOT_V_GAP);
    root.setPadding(new Insets(ROOT_PADDING));
    root.getStyleClass().add("action-panel");

    ComboBox<Integer> sourceSelector = new ComboBox<>();
    sourceSelector.getItems().addAll(exchangeableSources(model));
    sourceSelector.getSelectionModel().selectFirst();

    Spinner<Integer> quantitySpinner = new Spinner<>();
    quantitySpinner.setEditable(true);

    GridPane targetGrid = new GridPane();
    targetGrid.setHgap(TARGET_GRID_H_GAP);
    targetGrid.setVgap(TARGET_GRID_V_GAP);

    Label valueLabel = new Label();
    valueLabel.getStyleClass().add("chip-count-label");

    Button applyButton = new Button(uiText.getString("action.exchangeApply"));
    Button cancelButton = new Button(uiText.getString("action.exchangeCancel"));
    applyButton.getStyleClass().addAll("action-btn", "btn-exchange-chips");
    cancelButton.getStyleClass().add("action-btn");

    HBox actionButtons = new HBox(ACTION_BUTTONS_H_GAP, applyButton, cancelButton);
    actionButtons.setAlignment(Pos.CENTER_RIGHT);

    Map<Integer, Spinner<Integer>> targetSpinners = new LinkedHashMap<>();
    Runnable rebuildTargets = () -> rebuildExchangeTargets(
        model, sourceSelector.getValue(), quantitySpinner, targetGrid, targetSpinners,
        valueLabel, applyButton, uiText);
    sourceSelector.valueProperty().addListener((obs, o, n) -> rebuildTargets.run());
    quantitySpinner.valueProperty().addListener((obs, o, n) ->
        updateExchangeValueAndApply(
            sourceSelector.getValue(), quantitySpinner.getValue(),
            targetSpinners, valueLabel, applyButton, uiText));

    cancelButton.setOnAction(e -> dialog.close());
    applyButton.setOnAction(e -> {
      applyExchange(model, sourceSelector.getValue(), quantitySpinner.getValue(), targetSpinners);
      dialog.close();
    });

    root.getChildren().addAll(
        new Label(uiText.getString("action.exchangeFrom")), sourceSelector,
        new Label(uiText.getString("action.exchangeQuantity")), quantitySpinner,
        new Label(uiText.getString("action.exchangeTargets")), targetGrid,
        valueLabel, actionButtons);

    rebuildTargets.run();
    Scene scene = new Scene(root, DIALOG_WIDTH, DIALOG_HEIGHT);
    if (owner.getScene() != null) {
      scene.getStylesheets().setAll(owner.getScene().getStylesheets());
    }
    dialog.setScene(scene);
    dialog.showAndWait();
  }

  private static List<Integer> exchangeableSources(ChipBettingState model) {
    return ChipBettingState.DEFAULT_CHIP_DENOMINATIONS.stream()
        .filter(d -> model.getAvailableCount(d) > 0)
        .filter(d -> ChipBettingState.DEFAULT_CHIP_DENOMINATIONS.stream().anyMatch(other -> other < d))
        .toList();
  }

  private static void rebuildExchangeTargets(
      ChipBettingState model,
      int sourceDenom,
      Spinner<Integer> quantitySpinner,
      GridPane targetGrid,
      Map<Integer, Spinner<Integer>> targetSpinners,
      Label valueLabel,
      Button applyButton,
      ResourceBundle uiText) {
    int maxQty = model.getAvailableCount(sourceDenom);
    quantitySpinner.setValueFactory(
        new SpinnerValueFactory.IntegerSpinnerValueFactory(1, maxQty, 1));
    targetGrid.getChildren().clear();
    targetSpinners.clear();

    int row = 0;
    for (int denom : ChipBettingState.DEFAULT_CHIP_DENOMINATIONS) {
      if (denom >= sourceDenom) {
        continue;
      }
      Label label = new Label(String.valueOf(denom));
      Spinner<Integer> spinner = new Spinner<>(0, Math.max(sourceDenom * maxQty, 1), 0);
      spinner.setEditable(true);
      spinner.valueProperty().addListener((obs, o, n) ->
          updateExchangeValueAndApply(sourceDenom, quantitySpinner.getValue(),
              targetSpinners, valueLabel, applyButton, uiText));
      targetSpinners.put(denom, spinner);
      targetGrid.addRow(row++, label, spinner);
    }
    updateExchangeValueAndApply(sourceDenom, quantitySpinner.getValue(),
        targetSpinners, valueLabel, applyButton, uiText);
  }

  private static void updateExchangeValueAndApply(
      int sourceDenom,
      int sourceQty,
      Map<Integer, Spinner<Integer>> targetSpinners,
      Label valueLabel,
      Button applyButton,
      ResourceBundle uiText) {
    int required = sourceDenom * sourceQty;
    int targetValue = targetSpinners.entrySet().stream()
        .mapToInt(e -> e.getKey() * e.getValue().getValue())
        .sum();
    valueLabel.setText(uiText.getString("action.exchangeValue") + " " + targetValue + " / " + required);
    applyButton.setDisable(required <= 0 || targetValue != required || targetSpinners.isEmpty());
  }

  private static void applyExchange(
      ChipBettingState model,
      int sourceDenom,
      int sourceQty,
      Map<Integer, Spinner<Integer>> targetSpinners) {
    Map<Integer, Integer> targetQty = new LinkedHashMap<>();
    for (Map.Entry<Integer, Spinner<Integer>> entry : targetSpinners.entrySet()) {
      targetQty.put(entry.getKey(), entry.getValue().getValue());
    }
    model.applyExchange(sourceDenom, sourceQty, targetQty);
  }
}
