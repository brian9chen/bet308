package oogasalad.view.dialogs;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ResourceBundle;
import java.util.function.Consumer;
import oogasalad.net.GameServerClient;
import org.junit.jupiter.api.Test;

class CloudSavesDialogContractTest {

  /** Owner may be null; these tests only exercise requireNonNull guards before UI builds. */
  private final ResourceBundle ui = ResourceBundle.getBundle("i18n.English");
  private final GameServerClient client = new GameServerClient("http://localhost:0");
  private final String token = "t";
  private final Consumer<java.nio.file.Path> onPlay = p -> {};
  private final Consumer<java.nio.file.Path> onAuthoring = p -> {};

  @Test
  void show_nullClient_throwsNullPointerException() {
    assertThrows(
        NullPointerException.class,
        () -> CloudSavesDialog.show(null, ui, null, token, onPlay, onAuthoring));
  }

  @Test
  void show_nullToken_throwsNullPointerException() {
    assertThrows(
        NullPointerException.class,
        () -> CloudSavesDialog.show(null, ui, client, null, onPlay, onAuthoring));
  }

  @Test
  void show_nullOnPlay_throwsNullPointerException() {
    assertThrows(
        NullPointerException.class,
        () -> CloudSavesDialog.show(null, ui, client, token, null, onAuthoring));
  }

  @Test
  void show_nullOnOpenInAuthoring_throwsNullPointerException() {
    assertThrows(
        NullPointerException.class,
        () -> CloudSavesDialog.show(null, ui, client, token, onPlay, null));
  }
}
