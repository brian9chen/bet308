package oogasalad.view.authoring;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import oogasalad.model.authoring.MacroAuthoringContext;
import oogasalad.model.authoring.MacroScopes;
import oogasalad.model.authoring.MacroSelection;
import oogasalad.model.authoring.PlayerDefinition;

/**
 * Authoring panel for player definitions and the player template.
 */
public class PlayerPanel extends VBox {

  private final ListView<String> playerList = new ListView<>();
  private final Map<String, PlayerDefinition> players = new LinkedHashMap<>();
  private final TextField newPlayerId = new TextField();
  private final ComboBox<String> roleBox = new ComboBox<>();
  private final ComboBox<String> typeBox = new ComboBox<>();
  private final Spinner<Integer> balanceSpinner =
      new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 100_000, 1000, 100));

  private final ComboBox<String> templateRoleBox = new ComboBox<>();
  private final ComboBox<String> templateTypeBox = new ComboBox<>();
  private final Spinner<Integer> templateBalanceSpinner =
      new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 100_000, 1000, 100));

  private boolean suppressWriteBack;

  private Runnable onMacroApplied = () -> {};
  private Supplier<MacroAuthoringContext> macroContextSupplier = MacroAuthoringContext::empty;

  public PlayerPanel() {
    getStyleClass().add("authoring-panel");
    setPadding(new Insets(20));
    setSpacing(12);

    roleBox.getItems().addAll("Player", "Dealer");
    roleBox.setValue("Player");
    typeBox.getItems().addAll("ai", "human", "llm");
    typeBox.setValue("ai");
    templateRoleBox.getItems().addAll("Player", "Dealer");
    templateRoleBox.setValue("Player");
    templateTypeBox.getItems().addAll("human", "ai", "llm");
    templateTypeBox.setValue("human");

    Label heading = new Label("Player Definitions");
    heading.getStyleClass().add("authoring-heading");

    newPlayerId.setPromptText("Player ID (e.g. AI_1, dealer)");
    newPlayerId.setPrefWidth(180);

    Button addBtn = new Button("Add Player");
    addBtn.getStyleClass().addAll("action-btn", "btn-active");
    addBtn.setOnAction(e -> {
      String id = newPlayerId.getText().trim();
      if (!id.isEmpty() && !players.containsKey(id)) {
        PlayerDefinition pd = new PlayerDefinition(
            id, roleBox.getValue(), typeBox.getValue(), balanceSpinner.getValue());
        players.put(id, pd);
        playerList.getItems().add(id);
        newPlayerId.clear();
      }
    });

    Button removeBtn = new Button("Remove");
    removeBtn.getStyleClass().add("action-btn");
    removeBtn.setOnAction(e -> {
      String sel = playerList.getSelectionModel().getSelectedItem();
      if (sel != null) {
        players.remove(sel);
        playerList.getItems().remove(sel);
      }
    });

    balanceSpinner.setEditable(true);

    playerList.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
      if (sel != null && players.containsKey(sel)) {
        suppressWriteBack = true;
        PlayerDefinition pd = players.get(sel);
        roleBox.setValue(pd.role());
        typeBox.setValue(pd.type());
        balanceSpinner.getValueFactory().setValue(pd.balance());
        suppressWriteBack = false;
      }
    });

    Runnable writeBackSelected = () -> {
      if (suppressWriteBack) {
        return;
      }
      String sel = playerList.getSelectionModel().getSelectedItem();
      if (sel != null) {
        players.put(sel, new PlayerDefinition(
            sel, roleBox.getValue(), typeBox.getValue(), balanceSpinner.getValue()));
      }
    };
    roleBox.valueProperty().addListener((obs, o, n) -> writeBackSelected.run());
    typeBox.valueProperty().addListener((obs, o, n) -> writeBackSelected.run());
    balanceSpinner.valueProperty().addListener((obs, o, n) -> writeBackSelected.run());

    GridPane playerProps = new GridPane();
    playerProps.setHgap(10);
    playerProps.setVgap(8);
    playerProps.addRow(0, label("Role"), roleBox);
    playerProps.addRow(1, label("Type"), typeBox);
    playerProps.addRow(2, label("Balance"), balanceSpinner);

    HBox controls = new HBox(8, newPlayerId, addBtn, removeBtn);
    controls.setAlignment(Pos.CENTER_LEFT);

    playerList.setPrefHeight(140);

    HBox split = new HBox(16, playerList, playerProps);
    HBox.setHgrow(playerList, Priority.ALWAYS);

    Label templateHeading = new Label("Player Template (for human players joining)");
    templateHeading.getStyleClass().add("authoring-heading");

    GridPane templateProps = new GridPane();
    templateProps.setHgap(10);
    templateProps.setVgap(8);
    templateProps.addRow(0, label("Role"), templateRoleBox);
    templateProps.addRow(1, label("Type"), templateTypeBox);
    templateProps.addRow(2, label("Balance"), templateBalanceSpinner);

    getChildren().addAll(heading, controls, split, templateHeading, templateProps);
  }

  /** Tab-scoped macros from {@code macros/players/}. */
  public void installMacros(Runnable markDirty) {
    this.onMacroApplied = markDirty != null ? markDirty : () -> {};
    HBox bar = new HBox(8, AuthoringMacroMenu.create(MacroScopes.PLAYERS, this::applyPlayerMacro));
    bar.setAlignment(Pos.CENTER_LEFT);
    getChildren().add(0, bar);
  }

  /**
   * Supplies ids from other tabs for macro dialogs (may be empty for player-only parameters).
   */
  public void setMacroContextSupplier(Supplier<MacroAuthoringContext> supplier) {
    this.macroContextSupplier = supplier != null ? supplier : MacroAuthoringContext::empty;
  }

  private void applyPlayerMacro(MacroSelection selection) {
    if (hasPlayerAuthoringContent()) {
      Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
      confirm.setTitle("Apply player macro");
      confirm.setHeaderText(null);
      confirm.setContentText(
          "Replace all player definitions and the player template with this macro?");
      Optional<ButtonType> choice = confirm.showAndWait();
      if (choice.isEmpty() || choice.get() != ButtonType.OK) {
        return;
      }
    }
    Optional<PlayerRosterGenerator.PlayerMacroResult> result =
        ParameterizedPlayerMacroRunner.load(
            selection,
            macroContextSupplier.get(),
            getScene() != null ? getScene().getWindow() : null);
    if (result.isEmpty()) {
      return;
    }
    PlayerRosterGenerator.PlayerMacroResult roster = result.get();
    load(roster.players(), roster.playerTemplate());
    onMacroApplied.run();
  }

  private boolean hasPlayerAuthoringContent() {
    return !players.isEmpty();
  }

  public void load(Map<String, PlayerDefinition> defs, PlayerDefinition template) {
    players.clear();
    playerList.getItems().clear();
    if (defs != null) {
      players.putAll(defs);
      playerList.getItems().addAll(defs.keySet());
    }
    if (template != null) {
      templateRoleBox.setValue(template.role() != null ? template.role() : "Player");
      templateTypeBox.setValue(template.type() != null ? template.type() : "human");
      templateBalanceSpinner.getValueFactory().setValue(template.balance());
    }
  }

  public Map<String, PlayerDefinition> buildPlayers() {
    return new LinkedHashMap<>(players);
  }

  public PlayerDefinition buildTemplate() {
    return new PlayerDefinition(
        null,
        templateRoleBox.getValue(),
        templateTypeBox.getValue(),
        templateBalanceSpinner.getValue());
  }

  private Label label(String text) {
    Label l = new Label(text);
    l.getStyleClass().add("authoring-label");
    return l;
  }
}
