package oogasalad.view.authoring;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import oogasalad.model.authoring.macro.MacroScopes;
import oogasalad.model.authoring.macro.MacroSelection;
import oogasalad.model.authoring.PoolDefinition;
import oogasalad.view.authoring.macro.AuthoringMacroMenu;
import oogasalad.view.authoring.macro.MacroAlerts;
import oogasalad.view.authoring.macro.PoolMacroApplier;
import oogasalad.view.authoring.tutorial.AuthoringTutorial;

/**
 * Authoring panel for money pool definitions with tile and chip-stack metaphor.
 *
 * @author Michael Lei
 * @author Andrew Li
 * @author Lydia Jung
 */
public class PoolPanel extends VBox implements PoolMacroLoadTarget {

  private static final int MAX_STACK_VISUAL = 8;
  private static final int FLOW_TILE_H_GAP = 12;
  private static final int FLOW_TILE_V_GAP = 12;
  private static final int PANEL_EDGE_INSET = 20;
  private static final int PANEL_MAIN_VGAP = 12;
  private static final int TILE_PANE_VERT_PAD = 8;
  private static final int TILE_PANE_WRAP_LENGTH = 520;
  private static final int TOOLBAR_HGAP = 10;
  private static final int EDIT_ROW_HGAP = 12;
  private static final int POOL_VALUE_MAX = 100_000;
  private static final int POOL_SPINNER_STEP = 10;
  private static final int MACRO_BAR_HGAP = 8;
  private static final int CHIP_STACK_VALUE_DIVISOR = 500;
  private static final int POOL_TILE_CHIP_RADIUS = 14;

  private final Map<String, PoolDefinition> pools = new LinkedHashMap<>();
  private final FlowPane tilePane = new FlowPane(FLOW_TILE_H_GAP, FLOW_TILE_V_GAP);
  private String selectedId;
  private final Spinner<Integer> valueSpinner =
      new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(
          0, POOL_VALUE_MAX, 0, POOL_SPINNER_STEP));
  private boolean suppressWriteBack;

  private Runnable onMacroApplied = () -> {};

  public PoolPanel() {
    getStyleClass().add("authoring-panel");
    setPadding(new Insets(PANEL_EDGE_INSET));
    setSpacing(PANEL_MAIN_VGAP);

    Label heading = new Label("Money pools");
    heading.getStyleClass().add("authoring-heading");
    AuthoringTutorial.register(heading, "authoring.tutorial.pools.heading");

    Label hint = new Label(
        "Pools hold chips between steps. Use depositToPool, awardPool, resetPool in phases.");
    hint.getStyleClass().add("authoring-hint");
    hint.setWrapText(true);
    AuthoringTutorial.register(hint, "authoring.tutorial.pools.hint");

    tilePane.setPadding(new Insets(TILE_PANE_VERT_PAD, 0, TILE_PANE_VERT_PAD, 0));
    tilePane.setPrefWrapLength(TILE_PANE_WRAP_LENGTH);

    Button addBtn = new Button("Add pool…");
    addBtn.getStyleClass().addAll("action-btn", "btn-active");
    addBtn.setOnAction(e -> showAddDialog());
    AuthoringTutorial.register(addBtn, "authoring.tutorial.pools.add");

    Button removeBtn = new Button("Remove selected");
    removeBtn.getStyleClass().add("action-btn");
    removeBtn.setOnAction(e -> removeSelected());
    AuthoringTutorial.register(removeBtn, "authoring.tutorial.pools.remove");

    HBox bar = new HBox(TOOLBAR_HGAP, addBtn, removeBtn);
    bar.setAlignment(Pos.CENTER_LEFT);

    Label editHeading = new Label("Initial value (selected pool)");
    editHeading.getStyleClass().add("authoring-label");
    AuthoringTutorial.register(editHeading, "authoring.tutorial.pools.initialValue");

    valueSpinner.setEditable(true);
    valueSpinner.valueProperty().addListener((obs, o, n) -> {
      if (suppressWriteBack || selectedId == null) {
        return;
      }
      pools.put(selectedId, new PoolDefinition(selectedId, n));
      refreshTiles();
    });

    HBox editRow = new HBox(EDIT_ROW_HGAP, editHeading, valueSpinner);
    editRow.setAlignment(Pos.CENTER_LEFT);

    VBox.setVgrow(tilePane, Priority.ALWAYS);
    getChildren().addAll(heading, hint, bar, tilePane, editRow);
  }

  /** Tab-scoped macros from {@code macros/pools/}. */
  public void installMacros(Runnable markDirty) {
    this.onMacroApplied = markDirty != null ? markDirty : () -> {};
    HBox bar =
        new HBox(MACRO_BAR_HGAP, AuthoringMacroMenu.create(MacroScopes.POOLS, this::applyPoolMacro));
    bar.setAlignment(Pos.CENTER_LEFT);
    getChildren().add(0, bar);
  }

  private void applyPoolMacro(MacroSelection selection) {
    if (hasPoolAuthoringContent()) {
      Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
      confirm.setTitle("Apply pool macro");
      confirm.setHeaderText(null);
      confirm.setContentText("Replace all pool definitions with this macro?");
      Optional<ButtonType> choice = confirm.showAndWait();
      if (choice.isEmpty() || choice.get() != ButtonType.OK) {
        return;
      }
    }
    try (InputStream in = getClass().getResourceAsStream(selection.fullClasspath())) {
      if (in == null) {
        throw new IOException("Resource not found: " + selection.fullClasspath());
      }
      PoolMacroApplier.apply(in, this);
      onMacroApplied.run();
    } catch (IOException ex) {
      MacroAlerts.showError("Macro failed", ex);
    }
  }

  private boolean hasPoolAuthoringContent() {
    return !pools.isEmpty();
  }

  public void load(Map<String, PoolDefinition> defs) {
    pools.clear();
    selectedId = null;
    if (defs != null) {
      pools.putAll(defs);
    }
    refreshTiles();
    if (!pools.isEmpty()) {
      select(pools.keySet().iterator().next());
    } else {
      setSpinnerValueQuietly(0);
    }
  }

  public Map<String, PoolDefinition> build() {
    return new LinkedHashMap<>(pools);
  }

  private void select(String id) {
    selectedId = pools.containsKey(id) ? id : null;
    refreshTiles();
    if (selectedId != null) {
      setSpinnerValueQuietly(pools.get(selectedId).initialValue());
    }
  }

  /**
   * Sets the value spinner without re-entering the change listener (which would mutate the pool
   * model and rebuild tiles). Used whenever the panel — not the user — drives the spinner value.
   */
  private void setSpinnerValueQuietly(int value) {
    suppressWriteBack = true;
    valueSpinner.getValueFactory().setValue(value);
    suppressWriteBack = false;
  }

  private void refreshTiles() {
    tilePane.getChildren().clear();
    for (PoolDefinition p : pools.values()) {
      tilePane.getChildren().add(buildTile(p));
    }
  }

  private StackPane buildTile(PoolDefinition p) {
    StackPane tile = new StackPane();
    tile.getStyleClass().add("authoring-pool-tile");
    if (p.id().equals(selectedId)) {
      tile.getStyleClass().add("authoring-pool-tile-selected");
    }
    tile.setOnMouseClicked(e -> select(p.id()));

    VBox content = new VBox(6);
    content.setAlignment(Pos.CENTER);
    content.setPadding(new Insets(10, 12, 10, 12));

    Label idLab = new Label(p.id());
    idLab.getStyleClass().add("authoring-pool-tile-id");

    StackPane stack = new StackPane();
    stack.getStyleClass().add("authoring-chip-stack");
    stack.setMinSize(56, 52);
    int chips = Math.min(
        MAX_STACK_VISUAL, 1 + p.initialValue() / CHIP_STACK_VALUE_DIVISOR);
    for (int i = 0; i < chips; i++) {
      Circle c = new Circle(POOL_TILE_CHIP_RADIUS);
      c.getStyleClass().addAll("authoring-pool-chip", "authoring-chip-stack-layer");
      c.setTranslateY(-i * 4);
      stack.getChildren().add(c);
    }

    Label valLab = new Label("$" + p.initialValue());
    valLab.getStyleClass().add("authoring-pool-tile-value");

    content.getChildren().addAll(idLab, stack, valLab);
    tile.getChildren().add(content);
    return tile;
  }

  private void removeSelected() {
    if (selectedId == null) {
      return;
    }
    pools.remove(selectedId);
    selectedId = null;
    if (!pools.isEmpty()) {
      select(pools.keySet().iterator().next());
    } else {
      setSpinnerValueQuietly(0);
    }
    refreshTiles();
  }

  private void showAddDialog() {
    Dialog<ButtonType> dlg = new Dialog<>();
    dlg.setTitle("New pool");
    dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

    TextField idField = new TextField();
    idField.setPromptText("unique id (e.g. pot)");
    Spinner<Integer> initSpin =
        new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 100_000, 0, 10));
    initSpin.setEditable(true);

    GridPane grid = new GridPane();
    grid.setHgap(10);
    grid.setVgap(10);
    grid.addRow(0, new Label("Pool id"), idField);
    grid.addRow(1, new Label("Initial value"), initSpin);
    dlg.getDialogPane().setContent(grid);

    dlg.showAndWait().ifPresent(bt -> {
      if (bt != ButtonType.OK) {
        return;
      }
      String id = idField.getText().trim();
      if (id.isEmpty() || pools.containsKey(id)) {
        return;
      }
      int v = initSpin.getValue();
      pools.put(id, new PoolDefinition(id, v));
      select(id);
    });
  }
}
