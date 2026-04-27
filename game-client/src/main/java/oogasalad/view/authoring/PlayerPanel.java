package oogasalad.view.authoring;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Slider;
import javafx.scene.control.Tooltip;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import oogasalad.model.authoring.macro.MacroAuthoringContext;
import oogasalad.model.authoring.macro.MacroScopes;
import oogasalad.model.authoring.macro.MacroSelection;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.constants.GameDefaults;
import oogasalad.view.ViewConstants;
import oogasalad.view.authoring.macro.AuthoringMacroMenu;
import oogasalad.view.authoring.macro.ParameterizedPlayerMacroRunner;
import oogasalad.view.authoring.tutorial.AuthoringTutorial;

/**
 * Authoring panel for player definitions and the player template. Seats are shown around a table
 * metaphor; order in the ring is the authored static play order (LinkedHashMap iteration order).
 *
 * @author Michael Lei
 * @author Andrew Li
 * @author Lydia Jung
 */
public class PlayerPanel extends VBox {

  private static final int PANEL_PAD = 20;
  private static final int PANEL_VGAP = 12;
  private static final int FELT_SIZE_PX = 320;
  private static final int BALANCE_SLIDER_MAX = 100_000;
  private static final int BALANCE_MAJOR_TICK = 10_000;
  private static final int BALANCE_BLOCK_INCREMENT = 100;
  private static final int BALANCE_SNAP_STEP = 100;
  private static final int HBAR_SPACING = 10;
  private static final int TEMPLATE_BALANCE_HGAP = 10;
  private static final int TEMPLATE_HEAD_HGAP = 12;
  private static final int BALANCE_BLOCK_VGAP = 6;
  private static final int CHIP_PREVIEW_HGAP = 4;
  private static final int TEMPLATE_PROP_H_GAP = 10;
  private static final int TEMPLATE_PROP_V_GAP = 8;
  private static final int SEAT_CARD_WIDTH = 88;
  private static final int SEAT_RING_INSET = 56;
  private static final int DIALOG_FIELD_GAP = 10;
  private static final int DIALOG_BALANCE_HGAP = 10;
  private static final int CHIPS_FOR_PREVIEW_CAP = 25_000;
  private static final int[] CHIP_STACK_DENOMINATIONS = {5000, 1000, 500, 100};
  private static final int PREVIEW_MAX_CHIPS_PER_DENOM = 3;
  private static final int CHIP_CIRCLE_RADIUS = 7;

  /** Mutable seat row backing the circular UI and DnD reorder. */
  static final class AuthorSeat {

    final String id;
    String role;
    String type;
    int balance;

    AuthorSeat(String id, String role, String type, int balance) {
      this.id = id;
      this.role = role;
      this.type = type;
      this.balance = balance;
    }

    PlayerDefinition toDefinition() {
      return new PlayerDefinition(id, role, type, balance);
    }

    static AuthorSeat fromDefinition(PlayerDefinition pd) {
      return new AuthorSeat(pd.id(), pd.role(), pd.type(), pd.balance());
    }
  }

  private final ObservableList<AuthorSeat> seats = FXCollections.observableArrayList();
  private final Pane seatLayer = new Pane();
  private final StackPane tableRoot = new StackPane();
  private final Map<String, Node> seatNodes = new LinkedHashMap<>();

  private AuthorSeat selectedSeat;
  private int defaultBalanceForNew = GameDefaults.DEFAULT_STARTING_BALANCE;

  private final Slider balanceSlider = new Slider(
      0, BALANCE_SLIDER_MAX, GameDefaults.DEFAULT_STARTING_BALANCE);
  private final Label balanceValueLabel = new Label();
  private final HBox chipPreview = new HBox(CHIP_PREVIEW_HGAP);

  private final ComboBox<String> templateRoleBox = new ComboBox<>();
  private final ComboBox<String> templateTypeBox = new ComboBox<>();
  private final Slider templateBalanceSlider = new Slider(
      0, BALANCE_SLIDER_MAX, GameDefaults.DEFAULT_STARTING_BALANCE);
  private final Label templateBalanceLabel = new Label();

  private Runnable onMacroApplied = () -> {};
  private Supplier<MacroAuthoringContext> macroContextSupplier = MacroAuthoringContext::empty;

  public PlayerPanel() {
    getStyleClass().add("authoring-panel");
    setPadding(new Insets(PANEL_PAD));
    setSpacing(PANEL_VGAP);

    templateRoleBox.getItems().addAll("Player", "Dealer");
    templateRoleBox.setValue("Player");
    templateTypeBox.getItems().addAll("human", "ai", "llm");
    templateTypeBox.setValue("human");

    Label heading = new Label("Player Setup");
    heading.getStyleClass().add("authoring-heading");
    AuthoringTutorial.register(heading, "authoring.tutorial.players.heading");

    Label orderHint = new Label(
        "Seat order (clockwise) is the authored order for static non-dealer players in JSON.");
    orderHint.getStyleClass().add("authoring-hint");
    orderHint.setWrapText(true);
    AuthoringTutorial.register(orderHint, "authoring.tutorial.players.orderHint");

    Region felt = new Region();
    felt.getStyleClass().add("authoring-player-table");
    felt.setMinSize(FELT_SIZE_PX, FELT_SIZE_PX);
    felt.setPrefSize(FELT_SIZE_PX, FELT_SIZE_PX);

    seatLayer.setPickOnBounds(false);
    seatLayer.setMinSize(FELT_SIZE_PX, FELT_SIZE_PX);
    seatLayer.setPrefSize(FELT_SIZE_PX, FELT_SIZE_PX);

    tableRoot.getChildren().addAll(felt, seatLayer);
    tableRoot.getStyleClass().add("authoring-player-table-root");

    balanceSlider.setShowTickLabels(false);
    balanceSlider.setMajorTickUnit(BALANCE_MAJOR_TICK);
    balanceSlider.setBlockIncrement(BALANCE_BLOCK_INCREMENT);
    installBalanceSnapListener(balanceSlider, snapped -> {
      balanceValueLabel.setText("$" + snapped);
      refreshChipPreview(snapped);
      if (selectedSeat != null) {
        selectedSeat.balance = snapped;
      } else {
        defaultBalanceForNew = snapped;
      }
    });

    Button addSeatBtn = new Button("+ Seat");
    addSeatBtn.getStyleClass().addAll("action-btn", "btn-active");
    addSeatBtn.setOnAction(e -> showSeatDialog(null));
    AuthoringTutorial.register(addSeatBtn, "authoring.tutorial.players.addSeat");

    Button removeBtn = new Button("Remove selected");
    removeBtn.getStyleClass().add("action-btn");
    removeBtn.setOnAction(e -> removeSelected());
    AuthoringTutorial.register(removeBtn, "authoring.tutorial.players.removeSeat");

    HBox topBar = new HBox(HBAR_SPACING, addSeatBtn, removeBtn);
    topBar.setAlignment(Pos.CENTER_LEFT);

    Label balHeading = new Label("Starting balance (selected seat, or default for new seats)");
    balHeading.getStyleClass().add("authoring-label");
    balHeading.setMinWidth(0);
    HBox.setHgrow(balHeading, Priority.ALWAYS);
    AuthoringTutorial.register(balHeading, "authoring.tutorial.players.balanceHeading");

    balanceValueLabel.setText("$" + GameDefaults.DEFAULT_STARTING_BALANCE);
    balanceValueLabel.getStyleClass().add("authoring-seat-balance-readout");
    AuthoringTutorial.register(balanceValueLabel, "authoring.tutorial.players.balanceReadout");
    chipPreview.setAlignment(Pos.CENTER_LEFT);
    refreshChipPreview(GameDefaults.DEFAULT_STARTING_BALANCE);

    VBox balanceBlock = new VBox(BALANCE_BLOCK_VGAP,
        new HBox(TEMPLATE_HEAD_HGAP, balHeading, balanceValueLabel),
        balanceSlider, chipPreview);

    Label templateHeading = new Label("Players joining at runtime (template)");
    templateHeading.getStyleClass().add("authoring-heading");
    AuthoringTutorial.register(templateHeading, "authoring.tutorial.players.templateHeading");

    installBalanceSnapListener(
        templateBalanceSlider, snapped -> templateBalanceLabel.setText("$" + snapped));
    templateBalanceLabel.setText("$" + GameDefaults.DEFAULT_STARTING_BALANCE);
    templateBalanceLabel.getStyleClass().add("authoring-seat-balance-readout");

    GridPane templateProps = new GridPane();
    templateProps.setHgap(TEMPLATE_PROP_H_GAP);
    templateProps.setVgap(TEMPLATE_PROP_V_GAP);
    templateProps.addRow(0, label("Role", "authoring.tutorial.players.templateRole"), templateRoleBox);
    templateProps.addRow(1, label("Type", "authoring.tutorial.players.templateType"), templateTypeBox);
    templateProps.addRow(
        2,
        label("Balance", "authoring.tutorial.players.templateBalance"),
        new HBox(TEMPLATE_BALANCE_HGAP, templateBalanceSlider, templateBalanceLabel));

    seats.addListener((ListChangeListener<AuthorSeat>) c -> {
      while (c.next()) {
        // drain change
      }
      rebuildSeatNodes();
    });

    seatLayer.widthProperty().addListener((o, ov, nv) -> layoutSeats());
    seatLayer.heightProperty().addListener((o, ov, nv) -> layoutSeats());

    getChildren().addAll(heading, orderHint, topBar, tableRoot, balanceBlock,
        templateHeading, templateProps);

    rebuildSeatNodes();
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
    return !seats.isEmpty();
  }

  public void load(Map<String, PlayerDefinition> defs, PlayerDefinition template) {
    seats.clear();
    selectedSeat = null;
    if (defs != null) {
      for (PlayerDefinition pd : defs.values()) {
        seats.add(AuthorSeat.fromDefinition(pd));
      }
    }
    if (template != null) {
      templateRoleBox.setValue(template.role() != null ? template.role() : "Player");
      templateTypeBox.setValue(template.type() != null ? template.type() : "human");
      int tb = template.balance();
      templateBalanceSlider.setValue(tb);
      templateBalanceLabel.setText("$" + tb);
    }
    if (!seats.isEmpty()) {
      selectSeat(seats.get(0));
    } else {
      balanceSlider.setValue(defaultBalanceForNew);
    }
  }

  public Map<String, PlayerDefinition> buildPlayers() {
    LinkedHashMap<String, PlayerDefinition> map = new LinkedHashMap<>();
    for (AuthorSeat s : seats) {
      map.put(s.id, s.toDefinition());
    }
    return map;
  }

  public PlayerDefinition buildTemplate() {
    int bal = (int) Math.round(templateBalanceSlider.getValue());
    return new PlayerDefinition(
        null,
        templateRoleBox.getValue(),
        templateTypeBox.getValue(),
        bal);
  }

  private static Label label(String text, String tutorialBundleKey) {
    Label l = new Label(text);
    l.getStyleClass().add("authoring-label");
    AuthoringTutorial.register(l, tutorialBundleKey);
    return l;
  }

  private void rebuildSeatNodes() {
    seatLayer.getChildren().clear();
    seatNodes.clear();
    for (AuthorSeat s : seats) {
      StackPane card = buildSeatCard(s);
      seatNodes.put(s.id, card);
      seatLayer.getChildren().add(card);
    }
    layoutSeats();
  }

  private StackPane buildSeatCard(AuthorSeat seat) {
    StackPane card = new StackPane();
    card.getStyleClass().add("authoring-seat-card");
    card.setPrefSize(SEAT_CARD_WIDTH, ViewConstants.CARD_WIDTH);
    card.setMaxSize(SEAT_CARD_WIDTH, ViewConstants.CARD_WIDTH);

    VBox inner = new VBox(4);
    inner.setAlignment(Pos.CENTER);
    Label roleL = new Label(shortRole(seat.role));
    roleL.getStyleClass().add("authoring-seat-role");
    AuthoringTutorial.register(roleL, "authoring.tutorial.players.seatRole");
    Label typeL = new Label(seat.type);
    typeL.getStyleClass().add("authoring-seat-type");
    AuthoringTutorial.register(typeL, "authoring.tutorial.players.seatType");
    Label idL = new Label(seat.id);
    idL.getStyleClass().add("authoring-seat-id");
    idL.setTooltip(new Tooltip(seat.id));
    AuthoringTutorial.register(idL, "authoring.tutorial.players.seatId");
    inner.getChildren().addAll(roleL, typeL, idL);
    card.getChildren().add(inner);

    card.setOnMouseClicked(e -> selectSeat(seat));

    card.setOnDragDetected(e -> {
      if (!seats.contains(seat)) {
        return;
      }
      Dragboard db = card.startDragAndDrop(TransferMode.MOVE);
      ClipboardContent cc = new ClipboardContent();
      cc.putString(seat.id);
      db.setContent(cc);
      e.consume();
    });

    card.setOnDragOver(e -> {
      if (e.getGestureSource() != card && e.getDragboard().hasString()) {
        e.acceptTransferModes(TransferMode.MOVE);
      }
      e.consume();
    });

    card.setOnDragDropped(e -> {
      Dragboard db = e.getDragboard();
      boolean success = false;
      if (db.hasString()) {
        String dragId = db.getString();
        int from = -1;
        for (int j = 0; j < seats.size(); j++) {
          if (seats.get(j).id.equals(dragId)) {
            from = j;
            break;
          }
        }
        int to = seats.indexOf(seat);
        if (from >= 0 && to >= 0 && from != to) {
          AuthorSeat moved = seats.remove(from);
          seats.add(to, moved);
          success = true;
        }
      }
      e.setDropCompleted(success);
      e.consume();
    });

    ContextMenu menu = new ContextMenu();
    MenuItem edit = new MenuItem("Edit seat…");
    edit.setOnAction(ev -> showSeatDialog(seat));
    MenuItem del = new MenuItem("Delete");
    del.setOnAction(ev -> {
      seats.remove(seat);
      if (selectedSeat == seat) {
        selectedSeat = null;
        if (!seats.isEmpty()) {
          selectSeat(seats.get(0));
        } else {
          balanceSlider.setValue(defaultBalanceForNew);
        }
      }
    });
    menu.getItems().addAll(edit, del);
    card.setOnContextMenuRequested(ev -> menu.show(card, ev.getScreenX(), ev.getScreenY()));

    return card;
  }

  private static String shortRole(String role) {
    if (role == null) {
      return "?";
    }
    return role.startsWith("Deal") ? "Dealer" : "Player";
  }

  private void layoutSeats() {
    double w = seatLayer.getWidth() > 0 ? seatLayer.getWidth() : seatLayer.getPrefWidth();
    double h = seatLayer.getHeight() > 0 ? seatLayer.getHeight() : seatLayer.getPrefHeight();
    double cx = w / 2.0;
    double cy = h / 2.0;
    double radius = Math.min(w, h) / 2.0 - SEAT_RING_INSET;
    int n = seats.size();
    for (int i = 0; i < n; i++) {
      AuthorSeat s = seats.get(i);
      Node node = seatNodes.get(s.id);
      if (node == null) {
        continue;
      }
      double angle = -Math.PI / 2 + (n == 0 ? 0 : 2 * Math.PI * i / n);
      double x = cx + radius * Math.cos(angle) - node.prefWidth(-1) / 2.0;
      double y = cy + radius * Math.sin(angle) - node.prefHeight(-1) / 2.0;
      node.setLayoutX(x);
      node.setLayoutY(y);
    }
  }

  private void selectSeat(AuthorSeat seat) {
    selectedSeat = seat;
    for (Node n : seatNodes.values()) {
      n.getStyleClass().remove("authoring-seat-selected");
    }
    Node node = seatNodes.get(seat.id);
    if (node != null) {
      node.getStyleClass().add("authoring-seat-selected");
    }
    balanceSlider.setValue(seat.balance);
  }

  private void removeSelected() {
    if (selectedSeat == null) {
      return;
    }
    AuthorSeat rem = selectedSeat;
    seats.remove(rem);
    selectedSeat = null;
    if (!seats.isEmpty()) {
      selectSeat(seats.get(0));
    } else {
      balanceSlider.setValue(defaultBalanceForNew);
    }
  }

  private void showSeatDialog(AuthorSeat existing) {
    Dialog<ButtonType> dlg = new Dialog<>();
    dlg.setTitle(existing == null ? "Add seat" : "Edit seat");
    dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

    ComboBox<String> role = new ComboBox<>();
    role.getItems().addAll("Player", "Dealer");
    ComboBox<String> type = new ComboBox<>();
    type.getItems().addAll("human", "ai");

    if (existing != null) {
      role.setValue(existing.role);
      type.setValue(existing.type);
    } else {
      role.setValue("Player");
      type.setValue("ai");
    }

    GridPane grid = new GridPane();
    grid.setHgap(DIALOG_FIELD_GAP);
    grid.setVgap(DIALOG_FIELD_GAP);
    grid.addRow(0, new Label("Role"), role);
    grid.addRow(1, new Label("Type"), type);
    dlg.getDialogPane().setContent(grid);

    dlg.showAndWait().ifPresent(bt -> {
      if (bt != ButtonType.OK) {
        return;
      }
      String r = role.getValue();
      String t = type.getValue();
      if (existing != null) {
        existing.role = r;
        existing.type = t;
        rebuildSeatNodes();
        selectSeat(existing);
        return;
      }
      String id = nextSeatId();
      int bal = (int) Math.round(balanceSlider.getValue());
      AuthorSeat ns = new AuthorSeat(id, r, t, bal);
      seats.add(ns);
      selectSeat(ns);
    });
  }

  private String nextSeatId() {
    for (int n = 1; ; n++) {
      String candidate = "player_" + n;
      boolean taken = seats.stream().anyMatch(s -> s.id.equals(candidate));
      if (!taken) {
        return candidate;
      }
    }
  }

  /**
   * Installs a value listener that snaps the slider to the nearest 100, clamps it to the supported
   * balance range, and forwards the resulting integer to {@code onValue}. The self-correcting
   * setValue triggers the listener again, so {@code onValue} only sees stable, snapped values.
   */
  private static void installBalanceSnapListener(Slider slider, IntConsumer onValue) {
    slider.valueProperty().addListener((obs, o, n) -> {
      int snapped = Math.max(0, Math.min(BALANCE_SLIDER_MAX,
          (int) (Math.round(n.doubleValue() / BALANCE_SNAP_STEP) * BALANCE_SNAP_STEP)));
      if (snapped != n.intValue()) {
        slider.setValue(snapped);
        return;
      }
      onValue.accept(snapped);
    });
  }

  private void refreshChipPreview(int amount) {
    chipPreview.getChildren().clear();
    int[] denoms = CHIP_STACK_DENOMINATIONS;
    int[] counts = new int[denoms.length];
    int rest = Math.min(amount, CHIPS_FOR_PREVIEW_CAP);
    for (int d = 0; d < denoms.length; d++) {
      counts[d] = Math.min(PREVIEW_MAX_CHIPS_PER_DENOM, rest / denoms[d]);
      rest -= counts[d] * denoms[d];
    }
    String[] styles = {"authoring-chip-red", "authoring-chip-green", "authoring-chip-blue",
        "authoring-chip-gold"};
    for (int d = 0; d < denoms.length; d++) {
      for (int k = 0; k < counts[d]; k++) {
        Circle c = new Circle(CHIP_CIRCLE_RADIUS);
        c.getStyleClass().addAll("authoring-chip-decorative", styles[d]);
        chipPreview.getChildren().add(c);
      }
    }
    if (chipPreview.getChildren().isEmpty()) {
      Label empty = new Label("—");
      empty.getStyleClass().add("authoring-hint");
      chipPreview.getChildren().add(empty);
    }
  }
}
