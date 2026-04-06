package oogasalad.model.config;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import oogasalad.model.rules.ActionType;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link ActionPanelConfigs}.
 *
 * <p>These are pure data-shape tests — no JavaFX, no Mockito.
 * They exist to catch regressions when game configs are modified
 * (e.g. a button accidentally removed, wrong bet bounds, wrong flag).
 */
class ActionPanelConfigsTest {

  // -----------------------------------------------------------------------
  // Blackjack
  // -----------------------------------------------------------------------

  @Test
  void blackjack_hasExpectedButtonCount() {
    ActionPanelConfig config = ActionPanelConfigs.forBlackjack();
    assertEquals(4, config.buttons().size());
  }

  @Test
  void blackjack_containsExpectedActions() {
    List<ActionType> actions = ActionPanelConfigs.forBlackjack().buttons()
        .stream().map(ActionButtonConfig::action).toList();
    assertTrue(actions.contains(ActionType.HIT));
    assertTrue(actions.contains(ActionType.STAND));
    assertTrue(actions.contains(ActionType.DOUBLE_DOWN));
    assertTrue(actions.contains(ActionType.NEW_ROUND));
  }

  @Test
  void blackjack_bettingEnabled() {
    assertTrue(ActionPanelConfigs.forBlackjack().showBetControls());
  }

  @Test
  void blackjack_betBoundsArePositiveAndOrdered() {
    ActionPanelConfig config = ActionPanelConfigs.forBlackjack();
    assertTrue(config.minBet() > 0);
    assertTrue(config.maxBet() > config.minBet());
  }

  @Test
  void blackjack_defaultBetIsWithinBounds() {
    ActionPanelConfig config = ActionPanelConfigs.forBlackjack();
    assertTrue(config.defaultBet() >= config.minBet());
    assertTrue(config.defaultBet() <= config.maxBet());
  }

  @Test
  void blackjack_noButtonHasNullLabelOrStyleClass() {
    for (ActionButtonConfig btn : ActionPanelConfigs.forBlackjack().buttons()) {
      assertNotNull(btn.label(),      "label must not be null");
      assertNotNull(btn.styleClass(), "styleClass must not be null");
      assertFalse(btn.label().isBlank(),      "label must not be blank");
      assertFalse(btn.styleClass().isBlank(), "styleClass must not be blank");
    }
  }

  // -----------------------------------------------------------------------
  // Poker
  // -----------------------------------------------------------------------

  @Test
  void poker_hasExactlyFourButtons() {
    assertEquals(4, ActionPanelConfigs.forPoker().buttons().size());
  }

  @Test
  void poker_containsExpectedActions() {
    List<ActionType> actions = ActionPanelConfigs.forPoker().buttons()
        .stream().map(ActionButtonConfig::action).toList();
    assertTrue(actions.contains(ActionType.FOLD));
    assertTrue(actions.contains(ActionType.CALL));
    assertTrue(actions.contains(ActionType.RAISE));
    assertTrue(actions.contains(ActionType.CHECK));
  }

  @Test
  void poker_bettingEnabled() {
    assertTrue(ActionPanelConfigs.forPoker().showBetControls());
  }

  @Test
  void poker_defaultBetIsWithinBounds() {
    ActionPanelConfig config = ActionPanelConfigs.forPoker();
    assertTrue(config.defaultBet() >= config.minBet());
    assertTrue(config.defaultBet() <= config.maxBet());
  }

  // -----------------------------------------------------------------------
  // Uno
  // -----------------------------------------------------------------------

  @Test
  void uno_hasExactlyThreeButtons() {
    assertEquals(3, ActionPanelConfigs.forUno().buttons().size());
  }

  @Test
  void uno_containsExpectedActions() {
    List<ActionType> actions = ActionPanelConfigs.forUno().buttons()
        .stream().map(ActionButtonConfig::action).toList();
    assertTrue(actions.contains(ActionType.DRAW_CARD));
    assertTrue(actions.contains(ActionType.CALL_UNO));
    assertTrue(actions.contains(ActionType.NEW_ROUND));
  }

  @Test
  void uno_bettingDisabled() {
    assertFalse(ActionPanelConfigs.forUno().showBetControls());
  }

  @Test
  void uno_betValuesAreAllZero() {
    ActionPanelConfig config = ActionPanelConfigs.forUno();
    assertEquals(0, config.minBet());
    assertEquals(0, config.maxBet());
    assertEquals(0, config.defaultBet());
  }
}