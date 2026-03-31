package oogasalad.view.controls;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import oogasalad.model.config.ActionButtonConfig;
import oogasalad.model.config.ActionPanelConfig;
import oogasalad.model.rules.ActionType;

/**
 * Pure JavaFX view component representing the player's action panel.
 *
 * <p>Renders gameplay action buttons and optional bet input controls. The
 * set of buttons is fully driven by {@link ActionPanelConfig} supplied at
 * construction time.
 *
 * <p>User interactions are forwarded to the controller via callbacks registered
 * through {@link #setOnActionSelected(Consumer)} and {@link #setOnBetPlaced(Consumer)}.
 *
 * @author Andrew Li, Allen Yao, Michael Setji
 */
public class ActionPanel extends VBox implements ActionPanelView {

  private static final String DEFAULT_UI_BUNDLE = "i18n.English";


  /**
   * Maps each ActionType to its corresponding Button, built dynamically
   * from the config. Replaces the former hardcoded hitButton / standButton /
   * doubleDownButton fields.
   */
  private final Map<ActionType, Button> buttonMap = new HashMap<>();

  /** Container shown only during the WAITING/bet-placement phase. */
  private final HBox betContainer;
  private final Slider betSlider;
  private final TextField betField;
  private final Button placeBetButton;

  /** Retained from config for validation in {@link #fireBet()}. */
  private final int minBet;
  private final int maxBet;
  private final int defaultBet;
  private final ResourceBundle uiText;


  /**
   * Called when the user clicks a gameplay action button.
   * Receives the corresponding {@link ActionType}.
   */
  private Consumer<ActionType> onActionSelected;

  /**
   * Called when the user confirms a bet placement.
   * Receives the integer chip amount.
   */
  private Consumer<Integer> onBetPlaced;


  /**
   * Constructs the ActionPanel from the supplied configuration.
   *
   * <p>The constructor accepts an
   * {@link ActionPanelConfig} and loops over its {@link ActionButtonConfig}
   * list to build buttons dynamically. Adding or changing a game's actions
   * requires only a different config — this class is never modified.
   *
   * @param config the game-specific panel configuration; must not be {@code null}
   */
  public ActionPanel(ActionPanelConfig config) {
    this(config, ResourceBundle.getBundle(DEFAULT_UI_BUNDLE));
  }

  /**
   * Constructs the ActionPanel from the supplied configuration and text bundle.
   *
   * @param config the game-specific panel configuration; must not be {@code null}
   * @param uiText resource bundle for visible panel text
   */
  public ActionPanel(ActionPanelConfig config, ResourceBundle uiText) {
    super(12); // vertical spacing between rows
    Objects.requireNonNull(config, "config");
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    setPadding(new Insets(16));
    setAlignment(Pos.CENTER);
    getStyleClass().add("action-panel");

    this.minBet = config.minBet();
    this.maxBet = config.maxBet();
    this.defaultBet = config.defaultBet();

    this.betSlider = new Slider(minBet, maxBet, defaultBet);
    this.betField = new TextField(String.valueOf(defaultBet));
    this.placeBetButton = new Button(this.uiText.getString("action.placeBet"));
    
    Label betLabel = new Label(this.uiText.getString("action.yourBet"));
    betLabel.getStyleClass().add("bet-label");
    this.betContainer = new HBox(10, betLabel, betSlider, betField, placeBetButton);

    HBox gameplayButtons = buildGameplayButtons(config);
    setupBetControls();
    synchronizeBetInputControls();

    getChildren().addAll(gameplayButtons, betContainer);

    disableAllGameplayButtons();

    if (!config.showBetControls()) {
      showBetControls(false);
    }
  }

  private HBox buildGameplayButtons(ActionPanelConfig config) {
    HBox gameplayButtons = new HBox(10);
    gameplayButtons.setAlignment(Pos.CENTER);

    for (ActionButtonConfig btnConfig : config.buttons()) {
      Button button = buildActionButton(btnConfig.label(), btnConfig.styleClass());
      button.setOnAction(e -> fireAction(btnConfig.action()));
      buttonMap.put(btnConfig.action(), button);
      gameplayButtons.getChildren().add(button);
    }
    return gameplayButtons;
  }

  private void setupBetControls() {
    betSlider.setMajorTickUnit(100);
    betSlider.setSnapToTicks(false);
    betSlider.setShowTickLabels(true);
    betSlider.getStyleClass().add("bet-slider");

    betField.setPrefWidth(70);
    betField.getStyleClass().add("bet-field");

    placeBetButton.getStyleClass().addAll("action-btn", "btn-place-bet");
    placeBetButton.setOnAction(e -> fireBet());

    betContainer.setAlignment(Pos.CENTER);
    betContainer.setVisible(false);
    betContainer.setManaged(false);
  }

  private void synchronizeBetInputControls() {
    betSlider.valueProperty().addListener((obs, oldVal, newVal) ->
        betField.setText(String.valueOf(newVal.intValue()))
    );

    betField.textProperty().addListener((obs, oldVal, newVal) -> {
      if (newVal.matches("\\d*")) {
        try {
          int value = Integer.parseInt(newVal);
          if (value >= minBet && value <= maxBet) {
            betSlider.setValue(value);
          }
        } catch (NumberFormatException ignored) {
        }
      } else {
        betField.setText(oldVal);
      }
    });
  }


  /**
   * Updates which gameplay buttons are enabled based on the engine-approved
   * list of currently legal actions.
   *
   * @param availableActions the actions the engine currently permits
   */
  public void updateAvailableActions(List<ActionType> availableActions) {
    buttonMap.forEach((actionType, button) -> {
      boolean allowed = availableActions.contains(actionType);
      button.setDisable(!allowed);
      applyActiveStyle(button, allowed);
    });
  }

  /**
   * Shows or hides the bet input controls.
   *
   * <p>Bet controls are shown at the start of each round (WAITING state)
   * and hidden once a bet is placed and play begins.
   *
   * @param visible {@code true} to show bet controls, {@code false} to hide them
   */
  public void showBetControls(boolean visible) {
    betContainer.setVisible(visible);
    betContainer.setManaged(visible);
    placeBetButton.setDisable(!visible);
  }

  /**
   * Resets the panel to its initial between-rounds state:
   * all gameplay buttons disabled, bet controls visible.
   */
  public void resetForNewRound() {
    disableAllGameplayButtons();
    showBetControls(true);
    betSlider.setValue(defaultBet);
    betField.setText(String.valueOf(defaultBet));
  }


  /**
   * Registers the callback invoked when the user selects a gameplay action.
   *
   * @param handler a {@link Consumer} that receives the chosen {@link ActionType};
   *                must not be {@code null}
   */
  public void setOnActionSelected(Consumer<ActionType> handler) {
    this.onActionSelected = handler;
  }

  /**
   * Registers the callback invoked when the user confirms a bet.
   *
   * @param handler a {@link Consumer} that receives the bet amount in chips;
   *                must not be {@code null}
   */
  public void setOnBetPlaced(Consumer<Integer> handler) {
    this.onBetPlaced = handler;
  }


  /**
   * Creates a consistently styled, initially disabled action button.
   *
   * @param label      the button's display text
   * @param styleClass an additional CSS class for per-button styling
   * @return the configured {@link Button}
   */
  private Button buildActionButton(String label, String styleClass) {
    Button button = new Button(label);
    button.getStyleClass().addAll("action-btn", styleClass);
    button.setDisable(true);
    button.setMinWidth(110);
    return button;
  }

  /**
   * Disables all buttons and strips their active style.
   */
  private void disableAllGameplayButtons() {
    buttonMap.values().forEach(button -> {
      button.setDisable(true);
      button.getStyleClass().remove("btn-active");
    });
  }

  /**
   * Adds or removes the {@code "btn-active"} CSS class to reflect enabled state.
   *
   * @param button the button to style
   * @param active {@code true} if the button should appear active/enabled
   */
  private void applyActiveStyle(Button button, boolean active) {
    if (active) {
      if (!button.getStyleClass().contains("btn-active")) {
        button.getStyleClass().add("btn-active");
      }
    } else {
      button.getStyleClass().remove("btn-active");
    }
  }

  /**
   * Fires the action callback if a handler is registered.
   *
   * @param action the {@link ActionType} to dispatch
   */
  private void fireAction(ActionType action) {
    if (onActionSelected != null) {
      onActionSelected.accept(action);
    }
  }

  /**
   * Reads and validates the current bet amount, then fires the bet callback.
   * Shows an inline error state on the bet field if the value is out of range.
   */
  private void fireBet() {
    try {
      int amount = Integer.parseInt(betField.getText().trim());
      if (amount < minBet || amount > maxBet) {
        betField.getStyleClass().add("field-error");
        return;
      }
      betField.getStyleClass().remove("field-error");
      if (onBetPlaced != null) {
        onBetPlaced.accept(amount);
      }
    } catch (NumberFormatException e) {
      betField.getStyleClass().add("field-error");
    }
  }

  // package-private — for testing only
  HBox getBetContainer() { return betContainer; }
}