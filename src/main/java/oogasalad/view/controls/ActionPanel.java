package oogasalad.view.controls;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import oogasalad.model.config.ActionButtonConfig;
import oogasalad.model.config.ActionPanelConfig;
import oogasalad.model.rules.ActionType;

/**
 * JavaFX action panel with gameplay controls and chip-based betting controls.
 *
 * @author Andrew Li, Allen Yao, Michael Setji
 */
public class ActionPanel extends VBox implements ActionPanelView {

  private static final String DEFAULT_UI_BUNDLE = "i18n.English";

  private static final int VERTICAL_SPACING = 12;
  private static final int DEFAULT_PADDING = 16;
  private static final int HBOX_SPACING = 10;
  private static final int SMALL_SPACING = 8;
  private static final int MIN_ACTION_BTN_WIDTH = 110;
  private static final int MAX_VISIBLE_CHIPS = 18;

  private static final String CSS_ACTION_PANEL = "action-panel";
  private static final String CSS_ACTION_BTN = "action-btn";
  private static final String CSS_BTN_ACTIVE = "btn-active";
  private static final String CSS_BTN_PLACE_BET = "btn-place-bet";
  private static final String CSS_BET_LABEL = "bet-label";
  private static final String CSS_FIELD_ERROR = "field-error";
  private static final String CSS_CHIP_TRAY = "chip-tray";
  private static final String CSS_CHIP_BUTTON = "chip-btn";
  private static final String CSS_PLACED_CHIP_AREA = "placed-chip-area";
  private static final String CSS_PLACED_CHIP = "placed-chip";
  private static final String CSS_CHIP_COUNT_LABEL = "chip-count-label";
  private static final String CSS_BTN_UNDO_CHIP = "btn-undo-chip";
  private static final String CSS_BTN_CLEAR_BET = "btn-clear-bet";

  private static final String I18N_UNDO_CHIP = "action.undoChip";
  private static final String I18N_CLEAR_BET = "action.clearBet";
  private static final String I18N_ON_FELT = "action.onFelt";
  private static final String I18N_CHIP_BREAKDOWN_PREFIX = "action.chipBreakdownPrefix";
  private static final String I18N_CHIPS_AVAILABLE_PREFIX = "action.chipsAvailablePrefix";

  private static final String CHIP_COUNT_FORMAT = "%dx%d";
  private static final String CHIP_BUTTON_FORMAT = "%d%n x%d";
  private static final String CHIP_BREAKDOWN_SEPARATOR = "  ";
  private static final String EMPTY_CHIP_BREAKDOWN = "-";

  private final Map<ActionType, Button> buttonMap = new HashMap<>();
  private final Map<Integer, Button> chipButtons = new LinkedHashMap<>();

  private final VBox bettingBuilderContainer;
  private final VBox feltContainer;
  private final Label stackInventoryLabel;
  private final Label feltAmountLabel;
  private final Label betAmountLabel;
  private final Label chipBreakdownLabel;
  private final FlowPane pendingChipsPane;
  private final FlowPane feltChipsPane;
  private final Button undoChipButton;
  private final Button clearBetButton;
  private final Button placeBetButton;

  private final List<Integer> selectedChipHistory = new ArrayList<>();
  private final Map<Integer, Integer> pendingChipCounts = new LinkedHashMap<>();
  private final Map<Integer, Integer> availableChipCounts = new LinkedHashMap<>();
  private final Map<Integer, Integer> feltChipCounts = new LinkedHashMap<>();

  private final int minBet;
  private final int maxBet;
  private final int defaultBet;
  private final List<Integer> chipDenominations;
  private final ResourceBundle uiText;

  private int currentBalance;
  private int currentCommittedBet;
  private int currentBet;
  private boolean shouldSeedDefaultBet;

  private Consumer<ActionType> onActionSelected;
  private Consumer<Integer> onBetPlaced;

  /**
   * Creates an action panel using the default UI resource bundle.
   *
   * @param config game-specific action panel configuration
   */
  public ActionPanel(ActionPanelConfig config) {
    this(config, ResourceBundle.getBundle(DEFAULT_UI_BUNDLE));
  }

  /**
   * Creates an action panel using the supplied configuration and localized text bundle.
   *
   * @param config game-specific action panel configuration
   * @param uiText localized UI text bundle
   */
  public ActionPanel(ActionPanelConfig config, ResourceBundle uiText) {
    super(VERTICAL_SPACING);
    Objects.requireNonNull(config, "config");
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    setPadding(new Insets(DEFAULT_PADDING));
    setAlignment(Pos.CENTER);
    getStyleClass().add(CSS_ACTION_PANEL);

    this.minBet = config.minBet();
    this.maxBet = config.maxBet();
    this.defaultBet = clampBet(config.defaultBet());
    this.chipDenominations = normalizeChipDenominations(config.chipDenominations());
    if (config.showBetControls() && this.chipDenominations.isEmpty()) {
      throw new IllegalArgumentException("chipDenominations required when betting is enabled");
    }
    for (int denomination : chipDenominations) {
      pendingChipCounts.put(denomination, 0);
      availableChipCounts.put(denomination, 0);
      feltChipCounts.put(denomination, 0);
    }
    this.currentBalance = 0;
    this.currentCommittedBet = 0;
    this.currentBet = 0;
    this.shouldSeedDefaultBet = true;

    this.stackInventoryLabel = new Label();
    this.feltAmountLabel = new Label();
    this.betAmountLabel = new Label();
    this.betAmountLabel.setId("bet-amount-label");
    this.chipBreakdownLabel = new Label();
    this.chipBreakdownLabel.setId("chip-breakdown-label");
    this.pendingChipsPane = new FlowPane(HBOX_SPACING, 6);
    this.feltChipsPane = new FlowPane(HBOX_SPACING, 6);
    this.undoChipButton = new Button(localizedText(I18N_UNDO_CHIP));
    this.clearBetButton = new Button(localizedText(I18N_CLEAR_BET));
    this.placeBetButton = new Button(this.uiText.getString("action.placeBet"));
    this.bettingBuilderContainer = buildBettingBuilderContainer();
    this.feltContainer = buildFeltContainer();

    HBox gameplayButtons = buildGameplayButtons(config);
    setupBetControls(config.showBetControls());
    refreshChipVisuals(false);
    updateFeltDisplay();

    getChildren().addAll(gameplayButtons, bettingBuilderContainer, feltContainer);
    disableAllGameplayButtons();

    if (!config.showBetControls()) {
      showBetControls(false);
    }
  }

  private HBox buildGameplayButtons(ActionPanelConfig config) {
    HBox gameplayButtons = new HBox(HBOX_SPACING);
    gameplayButtons.setAlignment(Pos.CENTER);

    for (ActionButtonConfig btnConfig : config.buttons()) {
      Button button = buildActionButton(btnConfig.label(), btnConfig.styleClass());
      button.setOnAction(e -> fireAction(btnConfig.action()));
      buttonMap.put(btnConfig.action(), button);
      gameplayButtons.getChildren().add(button);
    }
    return gameplayButtons;
  }

  private VBox buildBettingBuilderContainer() {
    Label betLabel = new Label(this.uiText.getString("action.yourBet"));
    betLabel.getStyleClass().add(CSS_BET_LABEL);
    betAmountLabel.getStyleClass().add(CSS_BET_LABEL);
    stackInventoryLabel.getStyleClass().add(CSS_CHIP_COUNT_LABEL);
    chipBreakdownLabel.getStyleClass().add(CSS_CHIP_COUNT_LABEL);

    HBox bettingHeader = new HBox(HBOX_SPACING, betLabel, betAmountLabel, undoChipButton, clearBetButton,
        placeBetButton);
    bettingHeader.setAlignment(Pos.CENTER_LEFT);

    HBox chipTray = new HBox(HBOX_SPACING);
    chipTray.setAlignment(Pos.CENTER_LEFT);
    chipTray.getStyleClass().add(CSS_CHIP_TRAY);
    for (int denomination : chipDenominations) {
      Button chipButton = buildChipButton(denomination);
      chipButtons.put(denomination, chipButton);
      chipTray.getChildren().add(chipButton);
    }

    pendingChipsPane.getStyleClass().add(CSS_PLACED_CHIP_AREA);
    pendingChipsPane.setAlignment(Pos.CENTER_LEFT);
    pendingChipsPane.setPrefWrapLength(450);

    VBox container = new VBox(
        SMALL_SPACING, stackInventoryLabel, bettingHeader, chipTray, chipBreakdownLabel, pendingChipsPane);
    container.setAlignment(Pos.CENTER_LEFT);
    return container;
  }

  private VBox buildFeltContainer() {
    Label feltLabel = new Label(localizedText(I18N_ON_FELT));
    feltLabel.getStyleClass().add(CSS_BET_LABEL);
    feltAmountLabel.getStyleClass().add(CSS_BET_LABEL);

    feltChipsPane.getStyleClass().add(CSS_PLACED_CHIP_AREA);
    feltChipsPane.setAlignment(Pos.CENTER_LEFT);
    feltChipsPane.setPrefWrapLength(450);

    HBox feltHeader = new HBox(HBOX_SPACING, feltLabel, feltAmountLabel);
    feltHeader.setAlignment(Pos.CENTER_LEFT);
    VBox container = new VBox(SMALL_SPACING, feltHeader, feltChipsPane);
    container.setAlignment(Pos.CENTER_LEFT);
    return container;
  }

  private Button buildChipButton(int denomination) {
    Button chipButton = new Button(String.valueOf(denomination));
    chipButton.getStyleClass().add(CSS_CHIP_BUTTON);
    chipButton.setStyle(chipStyleForValue(denomination));
    chipButton.setOnAction(e -> addChip(denomination));
    chipButton.setDisable(true);
    return chipButton;
  }

  private void setupBetControls(boolean bettingEnabled) {
    placeBetButton.getStyleClass().addAll(CSS_ACTION_BTN, CSS_BTN_PLACE_BET);
    placeBetButton.setOnAction(e -> fireBet());

    undoChipButton.getStyleClass().addAll(CSS_ACTION_BTN, CSS_BTN_UNDO_CHIP);
    undoChipButton.setOnAction(e -> removeLastChip());

    clearBetButton.getStyleClass().addAll(CSS_ACTION_BTN, CSS_BTN_CLEAR_BET);
    clearBetButton.setOnAction(e -> clearBetSelection());

    bettingBuilderContainer.setAlignment(Pos.CENTER_LEFT);
    bettingBuilderContainer.setVisible(false);
    bettingBuilderContainer.setManaged(false);
    if (!bettingEnabled) {
      placeBetButton.setDisable(true);
      undoChipButton.setDisable(true);
      clearBetButton.setDisable(true);
    }
  }

  /**
   * Updates enabled/disabled state for gameplay action buttons.
   *
   * @param availableActions actions currently legal for the active player
   */
  public void updateAvailableActions(List<ActionType> availableActions) {
    buttonMap.forEach((actionType, button) -> {
      boolean allowed = availableActions.contains(actionType);
      button.setDisable(!allowed);
      applyActiveStyle(button, allowed);
    });
  }

  /**
   * Shows or hides chip-based betting controls for the active betting phase.
   *
   * @param visible true to show betting controls; false to hide
   */
  public void showBetControls(boolean visible) {
    bettingBuilderContainer.setVisible(visible);
    bettingBuilderContainer.setManaged(visible);
    placeBetButton.setDisable(!visible);
    if (!visible) {
      undoChipButton.setDisable(true);
      clearBetButton.setDisable(true);
      chipButtons.values().forEach(button -> button.setDisable(true));
    } else {
      refreshChipVisuals(false);
    }
  }

  /**
   * Resets interactive controls for the start of a new betting round.
   */
  public void resetForNewRound() {
    disableAllGameplayButtons();
    showBetControls(true);
    clearPendingSelection();
    resetBetToDefault();
    shouldSeedDefaultBet = false;
  }

  /**
   * Registers callback for gameplay actions (hit/stand/etc).
   *
   * @param handler action dispatch callback
   */
  public void setOnActionSelected(Consumer<ActionType> handler) {
    this.onActionSelected = handler;
  }

  /**
   * Registers callback for placing a committed bet.
   *
   * @param handler bet placement callback
   */
  public void setOnBetPlaced(Consumer<Integer> handler) {
    this.onBetPlaced = handler;
  }

  private Button buildActionButton(String label, String styleClass) {
    Button button = new Button(label);
    button.getStyleClass().addAll(CSS_ACTION_BTN, styleClass);
    button.setDisable(true);
    button.setMinWidth(MIN_ACTION_BTN_WIDTH);
    return button;
  }

  private void disableAllGameplayButtons() {
    buttonMap.values().forEach(button -> {
      button.setDisable(true);
      button.getStyleClass().remove(CSS_BTN_ACTIVE);
    });
  }

  private void applyActiveStyle(Button button, boolean active) {
    if (active) {
      if (!button.getStyleClass().contains(CSS_BTN_ACTIVE)) {
        button.getStyleClass().add(CSS_BTN_ACTIVE);
      }
    } else {
      button.getStyleClass().remove(CSS_BTN_ACTIVE);
    }
  }

  private void fireAction(ActionType action) {
    if (onActionSelected != null) {
      onActionSelected.accept(action);
    }
  }

  private void fireBet() {
    if (currentBet < minBet || currentBet > maxBet) {
      triggerBetErrorAnimation();
      return;
    }
    if (!canRepresentWithRemainingChips(currentBet, availableChipCounts)) {
      triggerBetErrorAnimation();
      return;
    }
    betAmountLabel.getStyleClass().remove(CSS_FIELD_ERROR);
    setFeltFromPending();
    if (onBetPlaced != null) {
      onBetPlaced.accept(currentBet);
    }
  }

  private void addChip(int denomination) {
    if (currentBet + denomination > maxBet || !hasAvailableChip(denomination)) {
      triggerBetErrorAnimation();
      return;
    }
    selectedChipHistory.add(denomination);
    pendingChipCounts.merge(denomination, 1, Integer::sum);
    currentBet += denomination;
    refreshChipVisuals(true);
  }

  private void removeLastChip() {
    if (selectedChipHistory.isEmpty()) {
      return;
    }
    int removed = selectedChipHistory.remove(selectedChipHistory.size() - 1);
    pendingChipCounts.computeIfPresent(removed, (k, v) -> Math.max(v - 1, 0));
    currentBet -= removed;
    refreshChipVisuals(false);
  }

  private void clearPendingSelection() {
    selectedChipHistory.clear();
    pendingChipCounts.replaceAll((k, v) -> 0);
    currentBet = 0;
  }

  private void clearBetSelection() {
    clearPendingSelection();
    refreshChipVisuals(false);
  }

  private void resetBetToDefault() {
    clearPendingSelection();
    if (defaultBet <= 0) {
      refreshChipVisuals(false);
      return;
    }
    Map<Integer, Integer> seed = allocateChipsForAmount(defaultBet, availableChipCounts);
    if (seed.isEmpty()) {
      refreshChipVisuals(false);
      return;
    }
    for (int denomination : chipDenominations) {
      int count = seed.getOrDefault(denomination, 0);
      for (int i = 0; i < count; i++) {
        selectedChipHistory.add(denomination);
        pendingChipCounts.merge(denomination, 1, Integer::sum);
        currentBet += denomination;
      }
    }
    refreshChipVisuals(false);
  }

  private void refreshChipVisuals(boolean animateChip) {
    betAmountLabel.setText(String.valueOf(currentBet));
    betAmountLabel.getStyleClass().remove(CSS_FIELD_ERROR);
    undoChipButton.setDisable(selectedChipHistory.isEmpty() || !isBettingUIActive());
    clearBetButton.setDisable(selectedChipHistory.isEmpty() || !isBettingUIActive());
    updateInventoryLabel();
    updateChipButtons();

    pendingChipsPane.getChildren().clear();
    List<Integer> visibleChips = selectedChipHistory;
    int startIndex = Math.max(0, visibleChips.size() - MAX_VISIBLE_CHIPS);
    for (int i = startIndex; i < visibleChips.size(); i++) {
      int denomination = visibleChips.get(i);
      Label chip = createPlacedChip(denomination);
      pendingChipsPane.getChildren().add(chip);
    }
    updateChipBreakdownLabel();

    if (animateChip && !pendingChipsPane.getChildren().isEmpty()) {
      Label latestChip = (Label) pendingChipsPane.getChildren().get(pendingChipsPane.getChildren().size() - 1);
      animatePlacedChip(latestChip);
      animateBetAmountPulse();
    }
  }

  private Label createPlacedChip(int denomination) {
    Label chip = new Label(String.valueOf(denomination));
    chip.getStyleClass().add(CSS_PLACED_CHIP);
    chip.setStyle(chipStyleForValue(denomination));
    return chip;
  }

  private void animatePlacedChip(Label chip) {
    chip.setOpacity(0.0);
    chip.setTranslateY(-14);
    chip.setScaleX(0.82);
    chip.setScaleY(0.82);

    FadeTransition fade = new FadeTransition(Duration.millis(170), chip);
    fade.setFromValue(0.0);
    fade.setToValue(1.0);

    TranslateTransition drop = new TranslateTransition(Duration.millis(170), chip);
    drop.setFromY(-14);
    drop.setToY(0);

    ScaleTransition pop = new ScaleTransition(Duration.millis(170), chip);
    pop.setFromX(0.82);
    pop.setFromY(0.82);
    pop.setToX(1.0);
    pop.setToY(1.0);

    new ParallelTransition(fade, drop, pop).play();
  }

  private void animateBetAmountPulse() {
    ScaleTransition pulse = new ScaleTransition(Duration.millis(120), betAmountLabel);
    pulse.setFromX(1.0);
    pulse.setFromY(1.0);
    pulse.setToX(1.08);
    pulse.setToY(1.08);
    pulse.setCycleCount(2);
    pulse.setAutoReverse(true);
    pulse.play();
  }

  private void triggerBetErrorAnimation() {
    if (!betAmountLabel.getStyleClass().contains(CSS_FIELD_ERROR)) {
      betAmountLabel.getStyleClass().add(CSS_FIELD_ERROR);
    }
    TranslateTransition shake = new TranslateTransition(Duration.millis(70), betAmountLabel);
    shake.setFromX(-4);
    shake.setToX(4);
    shake.setCycleCount(4);
    shake.setAutoReverse(true);
    shake.play();
  }

  private void updateChipBreakdownLabel() {
    if (selectedChipHistory.isEmpty()) {
      chipBreakdownLabel.setText(
          localizedText(I18N_CHIP_BREAKDOWN_PREFIX) + EMPTY_CHIP_BREAKDOWN);
      return;
    }
    List<String> parts = new ArrayList<>();
    for (int denomination : chipDenominations) {
      int count = pendingChipCounts.getOrDefault(denomination, 0);
      if (count > 0) {
        parts.add(CHIP_COUNT_FORMAT.formatted(denomination, count));
      }
    }
    chipBreakdownLabel.setText(
        localizedText(I18N_CHIP_BREAKDOWN_PREFIX) + String.join(CHIP_BREAKDOWN_SEPARATOR, parts));
  }

  private int clampBet(int requestedBet) {
    return Math.max(minBet, Math.min(maxBet, requestedBet));
  }

  private List<Integer> normalizeChipDenominations(List<Integer> configured) {
    if (configured == null || configured.isEmpty()) {
      return List.of();
    }
    List<Integer> clean = configured.stream()
        .filter(v -> v != null && v > 0)
        .distinct()
        .sorted(Collections.reverseOrder())
        .toList();
    return List.copyOf(clean);
  }

  private void updateInventoryLabel() {
    List<String> parts = new ArrayList<>();
    for (int denomination : chipDenominations) {
      int count = availableChipCounts.getOrDefault(denomination, 0);
      parts.add(CHIP_COUNT_FORMAT.formatted(denomination, count));
    }
    stackInventoryLabel.setText(localizedText(I18N_CHIPS_AVAILABLE_PREFIX)
        + String.join(CHIP_BREAKDOWN_SEPARATOR, parts));
  }

  private void updateChipButtons() {
    for (int denomination : chipDenominations) {
      int available = availableChipCounts.getOrDefault(denomination, 0);
      int selected = pendingChipCounts.getOrDefault(denomination, 0);
      int remaining = Math.max(available - selected, 0);
      Button button = chipButtons.get(denomination);
      if (button == null) {
        continue;
      }
      button.setText(CHIP_BUTTON_FORMAT.formatted(denomination, remaining));
      button.setDisable(!isBettingUIActive() || remaining <= 0 || currentBet + denomination > maxBet);
    }
  }

  private boolean hasAvailableChip(int denomination) {
    int available = availableChipCounts.getOrDefault(denomination, 0);
    int selected = pendingChipCounts.getOrDefault(denomination, 0);
    return available > selected;
  }

  private void updateFeltDisplay() {
    feltAmountLabel.setText(String.valueOf(currentCommittedBet));
    feltChipsPane.getChildren().clear();
    int chipsRendered = 0;
    for (int denomination : chipDenominations) {
      int count = feltChipCounts.getOrDefault(denomination, 0);
      for (int i = 0; i < count && chipsRendered < MAX_VISIBLE_CHIPS; i++) {
        feltChipsPane.getChildren().add(createPlacedChip(denomination));
        chipsRendered++;
      }
      if (chipsRendered >= MAX_VISIBLE_CHIPS) {
        break;
      }
    }
  }

  private void setFeltFromPending() {
    for (int denomination : chipDenominations) {
      feltChipCounts.put(denomination, pendingChipCounts.getOrDefault(denomination, 0));
    }
    currentCommittedBet = currentBet;
    updateFeltDisplay();
  }

  /**
   * Syncs chip controls with latest player state from the table model.
   *
   * @param playerBalance chips currently held by the player
   * @param committedBet chips currently committed on felt for this player
   */
  public void updateChipState(int playerBalance, int committedBet) {
    currentBalance = Math.max(playerBalance, 0);
    currentCommittedBet = Math.max(committedBet, 0);
    Map<Integer, Integer> nextAvailable = decomposeStackAmount(currentBalance);
    Map<Integer, Integer> nextFelt = decomposeAmount(currentCommittedBet);
    for (int denomination : chipDenominations) {
      availableChipCounts.put(denomination, nextAvailable.getOrDefault(denomination, 0));
      feltChipCounts.put(denomination, nextFelt.getOrDefault(denomination, 0));
    }
    if (shouldSeedDefaultBet && currentCommittedBet == 0) {
      resetBetToDefault();
      shouldSeedDefaultBet = false;
    }
    if (!selectionFitsAvailableInventory()) {
      clearPendingSelection();
    }
    refreshChipVisuals(false);
    updateFeltDisplay();
  }

  private boolean selectionFitsAvailableInventory() {
    for (int denomination : chipDenominations) {
      if (pendingChipCounts.getOrDefault(denomination, 0) > availableChipCounts.getOrDefault(denomination, 0)) {
        return false;
      }
    }
    return true;
  }

  private Map<Integer, Integer> decomposeAmount(int amount) {
    Map<Integer, Integer> counts = new LinkedHashMap<>();
    int remaining = Math.max(amount, 0);
    for (int denomination : chipDenominations) {
      int count = remaining / denomination;
      counts.put(denomination, count);
      remaining -= count * denomination;
    }
    return counts;
  }

  private Map<Integer, Integer> decomposeStackAmount(int amount) {
    Map<Integer, Integer> counts = new LinkedHashMap<>();
    for (int denomination : chipDenominations) {
      counts.put(denomination, 0);
    }
    int remaining = Math.max(amount, 0);
    if (remaining == 0) {
      return counts;
    }

    int minimumOneEachCost = chipDenominations.stream().mapToInt(Integer::intValue).sum();
    if (remaining >= minimumOneEachCost) {
      for (int denomination : chipDenominations) {
        counts.put(denomination, 1);
        remaining -= denomination;
      }
    }

    for (int denomination : chipDenominations) {
      int extra = remaining / denomination;
      counts.put(denomination, counts.get(denomination) + extra);
      remaining -= extra * denomination;
    }
    return counts;
  }

  private boolean canRepresentWithRemainingChips(int amount, Map<Integer, Integer> supply) {
    return !allocateChipsForAmount(amount, supply).isEmpty();
  }

  private Map<Integer, Integer> allocateChipsForAmount(int amount, Map<Integer, Integer> supply) {
    if (amount <= 0) {
      return Map.of();
    }
    Map<Integer, Integer> allocation = new LinkedHashMap<>();
    int remaining = amount;
    for (int denomination : chipDenominations) {
      int cap = supply.getOrDefault(denomination, 0);
      int take = Math.min(cap, remaining / denomination);
      allocation.put(denomination, take);
      remaining -= take * denomination;
    }
    if (remaining != 0) {
      return Map.of();
    }
    return allocation;
  }

  private String chipStyleForValue(int value) {
    String chipColor = chipColorForValue(value);
    return "-fx-background-color: " + chipColor + "; "
        + "-fx-text-fill: white; "
        + "-fx-font-weight: bold; "
        + "-fx-border-color: rgba(255,255,255,0.45); "
        + "-fx-border-width: 2px; "
        + "-fx-border-radius: 999; "
        + "-fx-background-radius: 999;";
  }

  private String chipColorForValue(int value) {
    if (value < 5) {
      return "#5c6bc0";
    }
    if (value < 20) {
      return "#26a69a";
    }
    if (value < 100) {
      return "#fb8c00";
    }
    if (value < 500) {
      return "#8e24aa";
    }
    return "#c62828";
  }

  private String localizedText(String key) {
    return uiText.getString(key);
  }

  /**
   * For testing purposes: verifies if the betting interface is currently active and managed.
   */
  boolean isBettingUIActive() {
    return bettingBuilderContainer.isVisible() && bettingBuilderContainer.isManaged();
  }
}