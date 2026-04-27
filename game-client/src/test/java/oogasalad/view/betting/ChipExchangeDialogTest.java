package oogasalad.view.betting;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.util.ResourceBundle;
import oogasalad.model.betting.ChipBettingState;
import org.junit.jupiter.api.Test;

/**
 * {@link ChipExchangeDialog} is package-private; tests live in the same package.
 */
class ChipExchangeDialogTest {

  @Test
  void show_whenExchangeNotAllowed_returnsImmediatelyWithoutThrowing() {
    ChipBettingState state = new ChipBettingState();
    state.reset();
    state.updateChipState(4, 0);
    org.junit.jupiter.api.Assertions.assertFalse(state.canOpenExchange());

    ResourceBundle uiText = ResourceBundle.getBundle("i18n.English");

    assertDoesNotThrow(() -> ChipExchangeDialog.show(null, state, uiText));
  }
}
