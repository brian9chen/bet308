package oogasalad.view.dialogs;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ResourceBundle;
import org.junit.jupiter.api.Test;

class LLMAuthoringDialogContractTest {

  @Test
  void show_nullOnSuccess_throwsNullPointerException() {
    ResourceBundle ui = ResourceBundle.getBundle("i18n.English");
    assertThrows(
        NullPointerException.class,
        () -> LLMAuthoringDialog.show(null, ui, null));
  }
}
