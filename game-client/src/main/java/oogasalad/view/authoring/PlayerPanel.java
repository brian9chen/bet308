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
import oogasalad.model.authoring.MacroAuthoringContext;
import oogasalad.model.authoring.MacroScopes;
import oogasalad.model.authoring.MacroSelection;
import oogasalad.model.authoring.PlayerDefinition;

/**
 * Authoring panel for player definitions and the player template. Seats are shown around a table
 * metaphor; order in the ring is the authored static play order (LinkedHashMap iteration order).
 *
 * @author Michael Lei
 * @author Andrew Li
 * @author Lydia Jung
 */
public class PlayerPanel extends VBox {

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
  private int defaultBalanceForNew = 1000;

  private final Slider balanceSlider = new Slider(0, 100_000, 1000);
  private final Label balanceValueLabel = new Label();
  private final HBox chipPreview = new HBox(4);

  private final ComboBox<String> templateRoleBox = new ComboBox<>();
  private final ComboBox<String> templateTypeBox = new ComboBox<>();
  private final Slider templateBalanceSlider = new Slider(0, 100_000, 1000);
  private final Label templateBalanceLabel = new Label();

  private Runnable onMacroApplied = () -> {};
  private Supplier<MacroAuthoringContext> macroContextSupplier = MacroAuthoringContext::empty;

  public PlayerPanel() {
    getStyleClass().add("authoring-panel");
    setPadding(new Insets(20));
    setSpacing(12);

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
    felt.setMinSize(320, 320);
    felt.setPrefSize(320, 320);

    seatLayer.setPickOnBounds(false);
    seatLayer.setMinSize(320, 320);
    seatLayer.setPrefSize(320, 320);

    tableRoot.getChildren().addAll(felt, seatLayer);
    tableRoot.getStyleClass().add("authoring-player-table-root");

    balanceSlider.setShowTickLabels(false);
    balanceSlider.setMajorTickUnit(10_000);
    balanceSlider.setBlockIncrement(100);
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

    HBox topBar = new HBox(10, addSeatBtn, removeBtn);
    topBar.setAlignment(Pos.CENTER_LEFT);

    Label balHeading = new Label("Starting balance (selected seat, or default for new seats)");
    balHeading.getStyleClass().add("authoring-label");
    balHeading.setMinWidth(0);
    HBox.setHgrow(balHeading, Priority.ALWAYS);
    AuthoringTutorial.register(balHeading, "authoring.tutorial.players.balanceHeading");

    balanceValueLabel.setText("$1000");
    balanceValueLabel.getStyleClass().add("authoring-seat-balance-readout");
    AuthoringTutorial.register(balanceValueLabel, "authoring.tutorial.players.balanceReadout");
    chipPreview.setAlignment(Pos.CENTER_LEFT);
    refreshChipPreview(1000);

    VBox balanceBlock = new VBox(6, new HBox(12, balHeading, balanceValueLabel),
        balanceSlider, chipPreview);

    Label templateHeading = new Label("Players joining at runtime (template)");
    templateHeading.getStyleClass().add("authoring-heading");
    AuthoringTutorial.register(templateHeading, "authoring.tutorial.players.templateHeading");

    installBalanceSnapListener(
        templateBalanceSlider, snapped -> templateBalanceLabel.setText("$" + snapped));
    templateBalanceLabel.setText("$1000");
    templateBalanceLabel.getStyleClass().add("authoring-seat-balance-readout");

    GridPane templateProps = new GridPane();
    templateProps.setHgap(10);
    templateProps.setVgap(8);
    templateProps.addRow(0, label("Role", "authoring.tutorial.players.templateRole"), templateRoleBox);
    templateProps.addRow(1, label("Type", "authoring.tutorial.players.templateType"), templateTypeBox);
    templateProps.addRow(
        2,
        label("Balance", "authoring.tutorial.players.templateBalance"),
        new HBox(10, templateBalanceSlider, templateBalanceLabel));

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
    card.setPrefSize(88, 72);
    card.setMaxSize(88, 72);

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
    double radius = Math.min(w, h) / 2.0 - 56;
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
    grid.setHgap(10);
    grid.setVgap(10);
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
      int snapped = Math.max(0, Math.min(100_000,
          (int) (Math.round(n.doubleValue() / 100.0) * 100)));
      if (snapped != n.intValue()) {
        slider.setValue(snapped);
        return;
      }
      onValue.accept(snapped);
    });
  }

  private void refreshChipPreview(int amount) {
    chipPreview.getChildren().clear();
    int[] denoms = {5000, 1000, 500, 100};
    int[] counts = new int[denoms.length];
    int rest = Math.min(amount, 25_000);
    for (int d = 0; d < denoms.length; d++) {
      counts[d] = Math.min(3, rest / denoms[d]);
      rest -= counts[d] * denoms[d];
    }
    String[] styles = {"authoring-chip-red", "authoring-chip-green", "authoring-chip-blue",
        "authoring-chip-gold"};
    for (int d = 0; d < denoms.length; d++) {
      for (int k = 0; k < counts[d]; k++) {
        Circle c = new Circle(7);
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
