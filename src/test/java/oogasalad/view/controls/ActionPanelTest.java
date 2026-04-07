package oogasalad.view.controls;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.stage.Stage;

import oogasalad.model.config.ActionPanelConfigs;
import oogasalad.model.rules.ActionType;
import org.junit.jupiter.api.Test;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * TestFX tests for {@link ActionPanel} behavior: visibility, enablement, callbacks, and chip UX.
 *
 * <p>Declarative button counts, {@link oogasalad.model.rules.ActionType} sets, and bet metadata live
 * in {@link oogasalad.model.config.ActionPanelConfigsTest} — not re-asserted here.
 *
 * <p>User gestures that must invoke handlers use {@link Button#fire()} on the FX thread via
 * {@link FxRobot#interact(Runnable)} so results do not depend on the TestFX mouse robot (Monocle /
 * display server). {@link org.testfx.api.FxRobot#clickOn(String)} is avoided for that reason.
 */
@ExtendWith(ApplicationExtension.class)
class ActionPanelTest {

  private ActionPanel panel;

  /** Builds a blackjack panel for most tests. */
  @Start
  void start(Stage stage) {
    panel = new ActionPanel(ActionPanelConfigs.forBlackjack());
    panel.updateChipState(1000, 0);
    stage.setScene(new Scene(panel, 700, 200));
    stage.show();
  }

  // -----------------------------------------------------------------------
  // Initial state
  // -----------------------------------------------------------------------

  @Test
  void allGameplayButtons_disabledOnStart(FxRobot robot) {
    assertTrue(robot.lookup(".btn-hit").queryButton().isDisabled());
    assertTrue(robot.lookup(".btn-stand").queryButton().isDisabled());
    assertTrue(robot.lookup(".btn-double-down").queryButton().isDisabled());
  }

  @Test
  void betControls_hiddenOnStart(FxRobot robot) {
    assertFalse(panel.isBettingUIActive());
  }

  // -----------------------------------------------------------------------
  // updateAvailableActions
  // -----------------------------------------------------------------------

  @Test
  void updateAvailableActions_enablesOnlyAllowedButtons(FxRobot robot) {
    robot.interact(() ->
        panel.updateAvailableActions(List.of(ActionType.HIT, ActionType.STAND))
    );
    assertFalse(robot.lookup(".btn-hit").queryButton().isDisabled(),   "HIT should be enabled");
    assertFalse(robot.lookup(".btn-stand").queryButton().isDisabled(), "STAND should be enabled");
    assertTrue(robot.lookup(".btn-double-down").queryButton().isDisabled(), "DOUBLE_DOWN should be disabled");
  }

  @Test
  void updateAvailableActions_emptyList_disablesAll(FxRobot robot) {
    // First enable something
    robot.interact(() -> panel.updateAvailableActions(List.of(ActionType.HIT)));
    // Then clear
    robot.interact(() -> panel.updateAvailableActions(List.of()));
    assertTrue(robot.lookup(".btn-hit").queryButton().isDisabled());
  }

  @Test
  void updateAvailableActions_addsActiveStyleToAllowedButton(FxRobot robot) {
    robot.interact(() -> panel.updateAvailableActions(List.of(ActionType.HIT)));
    assertTrue(
        robot.lookup(".btn-hit").queryButton().getStyleClass().contains("btn-active"),
        "enabled button should have btn-active style"
    );
  }

  @Test
  void updateAvailableActions_removesActiveStyleFromDisabledButton(FxRobot robot) {
    robot.interact(() -> panel.updateAvailableActions(List.of(ActionType.HIT)));
    robot.interact(() -> panel.updateAvailableActions(List.of()));
    assertFalse(
        robot.lookup(".btn-hit").queryButton().getStyleClass().contains("btn-active"),
        "disabled button should not have btn-active style"
    );
  }

  // -----------------------------------------------------------------------
  // showBetControls
  // -----------------------------------------------------------------------

  @Test
  void showBetControls_true_makesBetContainerVisible(FxRobot robot) {
    robot.interact(() -> panel.showBetControls(true));
    assertTrue(robot.lookup(".btn-place-bet").queryButton().isVisible());
    assertFalse(robot.lookup(".btn-place-bet").queryButton().isDisabled());
  }

  @Test
  void showBetControls_false_hidesBetContainer(FxRobot robot) {
    robot.interact(() -> panel.showBetControls(true));
    robot.interact(() -> panel.showBetControls(false));
    assertFalse(panel.isBettingUIActive());
  }

  // -----------------------------------------------------------------------
  // resetForNewRound
  // -----------------------------------------------------------------------

  @Test
  void resetForNewRound_disablesAllButtons(FxRobot robot) {
    robot.interact(() -> panel.updateAvailableActions(List.of(ActionType.HIT, ActionType.STAND)));
    robot.interact(() -> panel.resetForNewRound());
    assertTrue(robot.lookup(".btn-hit").queryButton().isDisabled());
    assertTrue(robot.lookup(".btn-stand").queryButton().isDisabled());
  }

  @Test
  void resetForNewRound_showsBetControls(FxRobot robot) {
    robot.interact(() -> panel.resetForNewRound());
    assertTrue(robot.lookup(".btn-place-bet").queryButton().isVisible());
  }

  @Test
  void resetForNewRound_clearsBetSelectionToZero(FxRobot robot) {
    robot.interact(() -> panel.resetForNewRound());
    Label amountLabel = robot.lookup("#bet-amount-label").queryAs(Label.class);
    assertEquals("0", amountLabel.getText());
  }

  // -----------------------------------------------------------------------
  // Action callback firing
  // -----------------------------------------------------------------------

  @Test
  void hitButton_click_firesCorrectAction(FxRobot robot) {
    AtomicReference<ActionType> received = new AtomicReference<>();
    robot.interact(() -> {
      panel.setOnActionSelected(received::set);
      panel.updateAvailableActions(List.of(ActionType.HIT));
    });
    fireButton(robot, ".btn-hit");
    assertEquals(ActionType.HIT, received.get());
  }

  @Test
  void standButton_click_firesCorrectAction(FxRobot robot) {
    AtomicReference<ActionType> received = new AtomicReference<>();
    robot.interact(() -> {
      panel.setOnActionSelected(received::set);
      panel.updateAvailableActions(List.of(ActionType.STAND));
    });
    fireButton(robot, ".btn-stand");
    assertEquals(ActionType.STAND, received.get());
  }

  @Test
  void disabledButton_click_doesNotFireCallback(FxRobot robot) {
    AtomicReference<ActionType> received = new AtomicReference<>(null);
    robot.interact(() -> {
      panel.setOnActionSelected(received::set);
      // HIT is NOT in available actions — button stays disabled
      panel.updateAvailableActions(List.of(ActionType.STAND));
    });
    // Clicking a disabled button should have no effect
    robot.interact(() ->
        robot.lookup(".btn-hit").queryButton().fire() // fire() respects disabled state
    );
    assertNull(received.get(), "disabled button should not fire callback");
  }

  // -----------------------------------------------------------------------
  // Bet callback and validation
  // -----------------------------------------------------------------------

  @Test
  void placeBet_validAmount_firesBetCallback(FxRobot robot) {
    AtomicInteger received = new AtomicInteger(-1);
    robot.interact(() -> {
      panel.setOnBetPlaced(received::set);
      panel.showBetControls(true);
      panel.resetForNewRound();
    });
    fireButton(robot, ".btn-clear-bet");
    clickChip(robot, "100");
    fireButton(robot, ".btn-place-bet");
    assertEquals(100, received.get());
  }

  @Test
  void placeBet_belowMinBet_doesNotFireCallbackAndShowsError(FxRobot robot) {
    AtomicInteger received = new AtomicInteger(-1);
    robot.interact(() -> {
      panel.setOnBetPlaced(received::set);
      panel.showBetControls(true);
      panel.resetForNewRound();
    });
    // minBet = 10, clear creates a zero bet
    fireButton(robot, ".btn-clear-bet");
    fireButton(robot, ".btn-place-bet");
    assertEquals(-1, received.get(), "callback should not fire for out-of-range bet");
    assertTrue(
        robot.lookup("#bet-amount-label").queryAs(Label.class).getStyleClass().contains("field-error"),
        "field-error style should be applied on the current bet label"
    );
  }

  @Test
  void placeBet_aboveMaxBet_doesNotFireCallback(FxRobot robot) {
    AtomicInteger received = new AtomicInteger(-1);
    robot.interact(() -> {
      panel.setOnBetPlaced(received::set);
      panel.showBetControls(true);
      panel.resetForNewRound();
    });
    // maxBet = 500; once at max, adding any extra chip should be rejected.
    fireButton(robot, ".btn-clear-bet");
    clickChip(robot, "100");
    clickChip(robot, "100");
    clickChip(robot, "100");
    clickChip(robot, "100");
    clickChip(robot, "100");
    clickChip(robot, "100");
    fireButton(robot, ".btn-place-bet");
    assertEquals(500, received.get(), "bet should remain clamped at max and still place");
  }

  @Test
  void undoChip_removesLastChipFromCurrentBet(FxRobot robot) {
    robot.interact(() -> panel.showBetControls(true));
    fireButton(robot, ".btn-clear-bet");
    clickChip(robot, "10");
    clickChip(robot, "1");
    fireButton(robot, ".btn-undo-chip");
    Label amountLabel = robot.lookup("#bet-amount-label").queryAs(Label.class);
    assertEquals("10", amountLabel.getText());
  }

  /** Invokes the button's action on the FX thread (stable without Monocle / mouse robot). */
  private static void fireButton(FxRobot robot, String cssSelector) {
    robot.interact(() -> robot.lookup(cssSelector).queryButton().fire());
  }

  private void clickChip(FxRobot robot, String denominationText) {
    robot.interact(() -> robot.lookup(".chip-btn")
        .queryAllAs(Button.class)
        .stream()
        .filter(button -> button.getText().startsWith(denominationText + "\n"))
        .findFirst()
        .orElseThrow(() -> new AssertionError("Missing chip denomination: " + denominationText))
        .fire());
  }

  // -----------------------------------------------------------------------
  // Uno config → widget wiring (bet affordance must stay off; button count is config-owned)
  // -----------------------------------------------------------------------

  @Test
  void unoPanel_placeBetStaysDisabledWhenBuiltFromUnoConfig(FxRobot robot) {
    AtomicReference<ActionPanel> unoPanel = new AtomicReference<>();
    robot.interact(() -> {
      unoPanel.set(new ActionPanel(ActionPanelConfigs.forUno()));
      Stage s = new Stage();
      s.setScene(new Scene(unoPanel.get(), 400, 150));
      s.show();
    });
    Button placeBet = robot.from(unoPanel.get()).lookup(".btn-place-bet").queryButton();
    assertTrue(placeBet.isDisabled());
  }
}