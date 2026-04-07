package oogasalad.view.dialog;

import java.net.URL;
import java.util.Objects;
import java.util.ResourceBundle;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.stage.Stage;
import oogasalad.util.RulesTextLoader;

/**
 * @author Lydia Jung
 */
public final class GameRulesDialog {

  private static final String RULES_TEXT_STYLE = "rules-dialog-text";

  private GameRulesDialog() {}

  public static void show(
      Stage owner, ResourceBundle uiText, String gameType, RulesTextLoader loader) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(uiText, "uiText");
    Objects.requireNonNull(gameType, "gameType");
    Objects.requireNonNull(loader, "loader");

    String body = resolveDisplayedRulesBody(gameType, uiText, loader);

    ButtonType closeType =
        new ButtonType(uiText.getString("help.close"), ButtonBar.ButtonData.CANCEL_CLOSE);

    Dialog<Void> dialog = new Dialog<>();
    dialog.initOwner(owner);
    dialog.setTitle(uiText.getString("help.dialogTitle"));
    DialogPane pane = dialog.getDialogPane();
    pane.getButtonTypes().add(closeType);
    URL css = GameRulesDialog.class.getResource("/css/game.css");
    if (css != null) {
      pane.getStylesheets().add(css.toExternalForm());
    }

    TextArea textArea = new TextArea(body);
    textArea.setEditable(false);
    textArea.setWrapText(true);
    textArea.setPrefRowCount(18);
    textArea.setPrefColumnCount(55);
    textArea.getStyleClass().add(RULES_TEXT_STYLE);

    ScrollPane scroll = new ScrollPane(textArea);
    scroll.setFitToWidth(true);
    scroll.setPadding(new Insets(8));
    pane.setContent(scroll);
    dialog.setResizable(true);

    dialog.showAndWait();
  }

  static String resolveDisplayedRulesBody(
      String gameType, ResourceBundle uiText, RulesTextLoader loader) {
    String body = loader.load(gameType, RulesTextLoader.localeFromUiBundle(uiText));
    if (body == null || body.isBlank()) {
      return uiText.getString("help.missing");
    }
    return body;
  }
}
