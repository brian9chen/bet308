package oogasalad.view.authoring.macro;

import javafx.scene.control.Alert;

/**
 * Shared alert helpers for macro authoring dialogs. Centralizes the error-display pattern used
 * by macro runners to avoid duplication.
 *
 * @author Andrew Li
 * @author Brian Chen
 */
public final class MacroAlerts {

  private MacroAlerts() {}

  public static void showError(String title, Throwable ex) {
    Alert alert = new Alert(Alert.AlertType.ERROR);
    alert.setTitle(title);
    alert.setHeaderText(null);
    alert.setContentText(ex.getMessage() != null ? ex.getMessage() : ex.toString());
    alert.showAndWait();
  }

  public static void showWarning(String title, String message) {
    Alert alert = new Alert(Alert.AlertType.WARNING);
    alert.setTitle(title);
    alert.setHeaderText(null);
    alert.setContentText(message);
    alert.showAndWait();
  }
}
