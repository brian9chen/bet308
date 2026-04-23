package oogasalad.view.dialogs;

import oogasalad.view.betting.ChipBalanceAdjustment;
import java.util.Objects;
import oogasalad.view.betting.ChipBalanceAdjustment;
import java.util.ResourceBundle;
import oogasalad.view.betting.ChipBalanceAdjustment;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Window;
import javafx.util.converter.LongStringConverter;

/**
 * Demo-only dialog to set chip balance by delta or preset buttons. Invokes the callback with the
 * new balance when the user confirms.
 */
public final class ChipWalletDialog {

  private ChipWalletDialog() {
  }

  public static void show(
      Window owner,
      ResourceBundle uiText,
      long currentChipBalance,
      Consumer<Long> onUserConfirmedNewBalance) {
    Objects.requireNonNull(uiText, "uiText");
    Objects.requireNonNull(onUserConfirmedNewBalance, "onUserConfirmedNewBalance");

    Dialog<Long> dialog = new Dialog<>();
    dialog.initOwner(owner);
    dialog.initModality(Modality.WINDOW_MODAL);
    dialog.setTitle(uiText.getString("profile.chipWalletTitle"));

    DialogPane pane = dialog.getDialogPane();
    pane.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
    if (owner != null && owner.getScene() != null) {
      pane.getStylesheets().setAll(owner.getScene().getStylesheets());
    }

    Label disclaimer = new Label(uiText.getString("profile.chipWalletDisclaimer"));
    disclaimer.setWrapText(true);
    disclaimer.setMaxWidth(420);
    disclaimer.getStyleClass().add("splash-subtitle");

    Label currentLabel =
        new Label(uiText.getString("profile.chipWalletCurrent") + ": " + currentChipBalance);
    currentLabel.getStyleClass().add("splash-subtitle");

    TextField deltaField = new TextField("0");
    deltaField.setPromptText(uiText.getString("profile.chipWalletDeltaPrompt"));

    GridPane presets = new GridPane();
    presets.setHgap(8);
    presets.setVgap(8);
    int row = 0;
    presets.add(makePresetButton(deltaField, +100), 0, row);
    presets.add(makePresetButton(deltaField, +500), 1, row);
    row++;
    presets.add(makePresetButton(deltaField, -100), 0, row);
    presets.add(makePresetButton(deltaField, -500), 1, row);

    VBox content = new VBox(12, disclaimer, currentLabel, deltaField, presets);
    content.setPadding(new Insets(8, 0, 0, 0));
    pane.setContent(content);

    dialog.setResultConverter(
        buttonType -> {
          if (buttonType != ButtonType.OK) {
            return null;
          }
          try {
            long delta = parseSignedLongOrThrow(deltaField.getText());
            return ChipBalanceAdjustment.newBalanceAfterDelta(currentChipBalance, delta);
          } catch (RuntimeException ex) {
            return null;
          }
        });

    dialog
        .showAndWait()
        .ifPresent(
            newBalance -> {
              if (newBalance != null && newBalance != currentChipBalance) {
                onUserConfirmedNewBalance.accept(newBalance);
              }
            });
  }

  private static Button makePresetButton(TextField deltaField, long presetDelta) {
    String sign = presetDelta > 0 ? "+" : "";
    Button button = new Button(sign + presetDelta);
    button.getStyleClass().add("action-btn");
    button.setOnAction(
        e -> {
          long current;
          try {
            current = parseSignedLongOrThrow(deltaField.getText());
          } catch (RuntimeException ex) {
            current = 0L;
          }
          deltaField.setText(Long.toString(current + presetDelta));
        });
    return button;
  }

  private static long parseSignedLongOrThrow(String rawText) {
    LongStringConverter converter = new LongStringConverter();
    Long parsed = converter.fromString(rawText.trim());
    if (parsed == null) {
      throw new NumberFormatException("not a long");
    }
    return parsed;
  }
}
