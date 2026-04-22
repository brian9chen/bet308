package oogasalad.view.controls;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import oogasalad.model.config.ActionPanelConfigs;
import oogasalad.model.rules.ActionType;
import org.junit.jupiter.api.Test;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * TestFX integration tests for {@link ActionPanel}.
 *
 * <p>For headless CI, add this JVM arg:
 * {@code -Dtestfx.robot=glass -Dglass.platform=Monocle -Dmonocle.platform=Headless}
 */
@ExtendWith(ApplicationExtension.class)
class ActionPanelTest {

  private ActionPanel panel;

  /** Builds a blackjack panel for most tests. */
  @Start
  void start(Stage stage) {
    panel = new ActionPanel(ActionPanelConfigs.forBlackjack());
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
  void resetForNewRound_restoresDefaultBetInField(FxRobot robot) {
    // Blackjack defaultBet = 50
    robot.interact(() -> panel.resetForNewRound());
    TextField betField = robot.lookup(".bet-field").queryAs(TextField.class);
    assertEquals("50", betField.getText());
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
    robot.clickOn(".btn-hit");
    assertEquals(ActionType.HIT, received.get());
  }

  @Test
  void standButton_click_firesCorrectAction(FxRobot robot) {
    AtomicReference<ActionType> received = new AtomicReference<>();
    robot.interact(() -> {
      panel.setOnActionSelected(received::set);
      panel.updateAvailableActions(List.of(ActionType.STAND));
    });
    robot.clickOn(".btn-stand");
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
    });
    robot.doubleClickOn(".bet-field").write("100");
    robot.clickOn(".btn-place-bet");
    assertEquals(100, received.get());
  }

  @Test
  void placeBet_belowMinBet_doesNotFireCallbackAndShowsError(FxRobot robot) {
    AtomicInteger received = new AtomicInteger(-1);
    robot.interact(() -> {
      panel.setOnBetPlaced(received::set);
      panel.showBetControls(true);
    });
    // minBet = 10; type 5 which is below minimum
    robot.doubleClickOn(".bet-field").write("5");
    robot.clickOn(".btn-place-bet");
    assertEquals(-1, received.get(), "callback should not fire for out-of-range bet");
    assertTrue(
        robot.lookup(".bet-field").queryAs(TextField.class).getStyleClass().contains("field-error"),
        "field-error style should be applied"
    );
  }

  @Test
  void placeBet_aboveMaxBet_doesNotFireCallback(FxRobot robot) {
    AtomicInteger received = new AtomicInteger(-1);
    robot.interact(() -> {
      panel.setOnBetPlaced(received::set);
      panel.showBetControls(true);
    });
    // maxBet = 500; type 999 which is above maximum
    robot.doubleClickOn(".bet-field").write("999");
    robot.clickOn(".btn-place-bet");
    assertEquals(-1, received.get());
  }

  @Test
  void betField_rejectsNonNumericInput(FxRobot robot) {
    robot.interact(() -> panel.showBetControls(true));
    robot.doubleClickOn(".bet-field").write("abc");
    TextField betField = robot.lookup(".bet-field").queryAs(TextField.class);
    // Non-numeric input should be rejected — field should not contain letters
    assertFalse(betField.getText().matches(".*[a-zA-Z].*"));
  }

  // -----------------------------------------------------------------------
  // Config-driven behaviour — Uno (no bet controls)
  // -----------------------------------------------------------------------

  @Test
  void unoPanel_betControlsPermanentlyHidden(FxRobot robot) {
    // Build a fresh Uno panel in a new scene on the FX thread
    AtomicReference<ActionPanel> unoPanel = new AtomicReference<>();
    AtomicReference<Stage> extra = new AtomicReference<>();
    try {
      robot.interact(() -> {
        unoPanel.set(new ActionPanel(ActionPanelConfigs.forUno()));
        Stage s = new Stage();
        extra.set(s);
        s.setScene(new Scene(unoPanel.get(), 400, 150));
        s.show();
      });
      Button placeBet = robot.from(unoPanel.get()).lookup(".btn-place-bet").queryButton();
      // showBetControls=false means bet button is permanently disabled
      assertTrue(placeBet.isDisabled());
    } finally {
      Stage s = extra.get();
      if (s != null) {
        robot.interact(s::close);
      }
    }
  }

  @Test
  void unoPanel_hasTwoButtons(FxRobot robot) {
    AtomicReference<ActionPanel> unoPanel = new AtomicReference<>();
    AtomicReference<Stage> extra = new AtomicReference<>();
    try {
      robot.interact(() -> {
        unoPanel.set(new ActionPanel(ActionPanelConfigs.forUno()));
        Stage s = new Stage();
        extra.set(s);
        s.setScene(new Scene(unoPanel.get(), 400, 150));
        s.show();
      });
      long buttonCount = robot.from(unoPanel.get())
          .lookup(".action-btn")
          .queryAllAs(Button.class)
          .stream()
          // exclude the place-bet button itself
          .filter(b -> !b.getStyleClass().contains("btn-place-bet"))
          .count();
      assertEquals(2, buttonCount);
    } finally {
      Stage s = extra.get();
      if (s != null) {
        robot.interact(s::close);
      }
    }
  }
}