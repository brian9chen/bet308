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
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import oogasalad.model.authoring.GameParameter;
import oogasalad.model.authoring.macro.MacroScopes;
import oogasalad.model.authoring.macro.MacroSelection;
import oogasalad.model.constants.GameDefaults;
import oogasalad.view.authoring.macro.AuthoringMacroMenu;
import oogasalad.view.authoring.macro.MacroAlerts;
import oogasalad.view.authoring.macro.ParamMacroApplier;
import oogasalad.view.authoring.tutorial.AuthoringTutorial;

/**
 * Authoring panel for game parameters as rule cards, templates, and custom entries.
 *
 * @author Michael Lei
 * @author Andrew Li
 * @author Lydia Jung
 */
public class ParamPanel extends VBox implements ParamMacroLoadTarget {

  private static final int BUST_STAND_MAX = 31;
  private static final int MIN_BET_AUTHORING_MAX = 50_000;
  private static final int MAX_BET_AUTHORING_MAX = 100_000;
  private static final int PANEL_PAD = 20;
  private static final int PANEL_V_SPACING = 12;
  private static final int TEMPLATE_H_GAP = 10;
  private static final int CARDS_TOP_PAD = 4;
  private static final int RULE_CARD_INSET = 12;
  private static final int RULE_CARD_INSET_H = 14;
  private static final int HEAD_ROW_H_GAP = 12;
  private static final int VALUE_ROW_H_GAP = 12;
  private static final int GENERIC_RULE_V_GAP = 8;
  private static final int ADD_CUSTOM_GRID_H_GAP = 10;
  private static final int ADD_CUSTOM_GRID_V_GAP = 10;
  private static final int MACRO_MENU_H_GAP = 8;

  private static final Map<String, RuleMeta> KNOWN = Map.of(
      "bustThreshold", new RuleMeta("Bust threshold", "Hand total that counts as bust", 1,
          BUST_STAND_MAX, 1),
      "minBet", new RuleMeta("Minimum bet", "Smallest wager in dollars", 1, MIN_BET_AUTHORING_MAX,
          1, true),
      "maxBet", new RuleMeta("Maximum bet", "Largest wager in dollars", 1, MAX_BET_AUTHORING_MAX,
          1, true),
      "dealerStandThreshold",
      new RuleMeta("Dealer stands on", "Dealer must stand at or above this total", 1, BUST_STAND_MAX, 1));

  private record RuleMeta(
      String title,
      String subtitle,
      int min,
      int max,
      int step,
      boolean currency) {

    RuleMeta(String title, String subtitle, int min, int max, int step) {
      this(title, subtitle, min, max, step, false);
    }
  }

  private final Map<String, GameParameter> params = new LinkedHashMap<>();
  private final VBox cardsBox = new VBox(TEMPLATE_H_GAP);

  private Runnable onMacroApplied = () -> {};

  public ParamPanel() {
    getStyleClass().add("authoring-panel");
    setPadding(new Insets(PANEL_PAD));
    setSpacing(PANEL_V_SPACING);

    Label heading = new Label("Game Rules");
    heading.getStyleClass().add("authoring-heading");
    AuthoringTutorial.register(heading, "authoring.tutorial.params.heading");

    Label hint = new Label(
        "Rules are constants in expressions as $params.<name>. Use templates or add custom keys.");
    hint.getStyleClass().add("authoring-hint");
    hint.setWrapText(true);
    AuthoringTutorial.register(hint, "authoring.tutorial.params.hint");

    Button blackjackBtn = new Button("Blackjack defaults");
    blackjackBtn.getStyleClass().addAll("action-btn", "btn-active");
    blackjackBtn.setOnAction(e -> applyBlackjackTemplate());
    AuthoringTutorial.register(blackjackBtn, "authoring.tutorial.params.blackjackDefaults");

    Button clearBtn = new Button("Clear all rules");
    clearBtn.getStyleClass().add("action-btn");
    clearBtn.setOnAction(e -> confirmClearAll());
    AuthoringTutorial.register(clearBtn, "authoring.tutorial.params.clearAll");

    Button addCustomBtn = new Button("Add custom rule…");
    addCustomBtn.getStyleClass().add("action-btn");
    addCustomBtn.setOnAction(e -> showAddCustomDialog());
    AuthoringTutorial.register(addCustomBtn, "authoring.tutorial.params.addCustom");

    HBox templates = new HBox(TEMPLATE_H_GAP, blackjackBtn, clearBtn, addCustomBtn);
    templates.setAlignment(Pos.CENTER_LEFT);

    cardsBox.setPadding(new Insets(CARDS_TOP_PAD, 0, 0, 0));

    ScrollPane scroll = new ScrollPane(cardsBox);
    scroll.setFitToWidth(true);
    scroll.getStyleClass().add("authoring-param-scroll");
    VBox.setVgrow(scroll, Priority.ALWAYS);

    getChildren().addAll(heading, hint, templates, scroll);
  }

  /** Tab-scoped macros from {@code macros/params/}. */
  public void installMacros(Runnable markDirty) {
    this.onMacroApplied = markDirty != null ? markDirty : () -> {};
    HBox bar =
        new HBox(MACRO_MENU_H_GAP, AuthoringMacroMenu.create(MacroScopes.PARAMS, this::applyParameterMacro));
    bar.setAlignment(Pos.CENTER_LEFT);
    getChildren().add(0, bar);
  }

  private void applyParameterMacro(MacroSelection selection) {
    if (hasParameterAuthoringContent()) {
      Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
      confirm.setTitle("Apply parameter macro");
      confirm.setHeaderText(null);
      confirm.setContentText("Replace all game parameters with this macro?");
      Optional<ButtonType> choice = confirm.showAndWait();
      if (choice.isEmpty() || choice.get() != ButtonType.OK) {
        return;
      }
    }
    try (InputStream in = getClass().getResourceAsStream(selection.fullClasspath())) {
      if (in == null) {
        throw new IOException("Resource not found: " + selection.fullClasspath());
      }
      ParamMacroApplier.apply(in, this);
      onMacroApplied.run();
    } catch (IOException ex) {
      MacroAlerts.showError("Macro failed", ex);
    }
  }

  private boolean hasParameterAuthoringContent() {
    return !params.isEmpty();
  }

  public void load(Map<String, GameParameter> defs) {
    params.clear();
    if (defs != null) {
      params.putAll(defs);
    }
    rebuildCards();
  }

  public Map<String, GameParameter> build() {
    return new LinkedHashMap<>(params);
  }

  private void rebuildCards() {
    cardsBox.getChildren().clear();
    for (Map.Entry<String, GameParameter> e : params.entrySet()) {
      String key = e.getKey();
      GameParameter gp = e.getValue();
      if (KNOWN.containsKey(key) && "number".equals(gp.type())) {
        cardsBox.getChildren().add(buildKnownNumberCard(key, gp));
      } else {
        cardsBox.getChildren().add(buildGenericCard(key, gp));
      }
    }
  }

  private VBox buildKnownNumberCard(String key, GameParameter gp) {
    RuleMeta meta = KNOWN.get(key);
    VBox card = new VBox(GENERIC_RULE_V_GAP);
    card.getStyleClass().addAll("authoring-rule-card", "authoring-rule-card-known");
    card.setPadding(new Insets(
        RULE_CARD_INSET, RULE_CARD_INSET_H, RULE_CARD_INSET, RULE_CARD_INSET_H));

    Label title = new Label(meta.title());
    title.getStyleClass().add("authoring-rule-card-title");
    AuthoringTutorial.register(title, "authoring.tutorial.params.ruleCardTitle");
    Label sub = new Label(meta.subtitle());
    sub.getStyleClass().add("authoring-hint");
    sub.setWrapText(true);
    AuthoringTutorial.register(sub, "authoring.tutorial.params.ruleCardSubtitle");

    int initial = toInt(gp.defaultValue(), meta.min());
    Spinner<Integer> spin =
        new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(
            meta.min(), meta.max(), clamp(initial, meta.min(), meta.max()), meta.step()));
    spin.setEditable(true);
    Label valueCaption = new Label(meta.currency() ? ("$" + spin.getValue()) : String.valueOf(spin.getValue()));
    valueCaption.getStyleClass().add("authoring-rule-value-caption");
    AuthoringTutorial.register(valueCaption, "authoring.tutorial.params.ruleValueCaption");

    spin.valueProperty().addListener((obs, o, n) -> {
      valueCaption.setText(meta.currency() ? ("$" + n) : String.valueOf(n));
      params.put(key, new GameParameter("number", n));
    });

    HBox head = new HBox(HEAD_ROW_H_GAP);
    head.setAlignment(Pos.CENTER_LEFT);
    Region grow = new Region();
    HBox.setHgrow(grow, Priority.ALWAYS);
    head.getChildren().addAll(title, grow, removeRuleButton(key));

    Label valueRowLabel = new Label(meta.currency() ? "Amount" : "Value");
    valueRowLabel.getStyleClass().add("authoring-label");
    AuthoringTutorial.register(valueRowLabel, "authoring.tutorial.params.ruleValueLabel");
    HBox row = new HBox(VALUE_ROW_H_GAP, valueRowLabel, spin, valueCaption);
    row.setAlignment(Pos.CENTER_LEFT);

    card.getChildren().addAll(head, sub, row);
    return card;
  }

  private VBox buildGenericCard(String key, GameParameter gp) {
    VBox card = new VBox(GENERIC_RULE_V_GAP);
    card.getStyleClass().add("authoring-rule-card");
    card.setPadding(new Insets(
        RULE_CARD_INSET, RULE_CARD_INSET_H, RULE_CARD_INSET, RULE_CARD_INSET_H));

    Label title = new Label("Custom: " + key);
    title.getStyleClass().add("authoring-rule-card-title");
    AuthoringTutorial.register(title, "authoring.tutorial.params.customRuleTitle");

    ComboBox<String> typeBox = new ComboBox<>();
    typeBox.getItems().addAll("number", "string", "boolean");
    typeBox.setValue(gp.type());

    TextField defField = new TextField(
        gp.defaultValue() != null ? String.valueOf(gp.defaultValue()) : "");

    Runnable write = () -> {
      Object val = parseDefault(typeBox.getValue(), defField.getText().trim());
      params.put(key, new GameParameter(typeBox.getValue(), val));
    };
    typeBox.valueProperty().addListener((o, a, b) -> write.run());
    defField.textProperty().addListener((o, a, b) -> write.run());

    GridPane grid = new GridPane();
    grid.setHgap(ADD_CUSTOM_GRID_H_GAP);
    grid.setVgap(GENERIC_RULE_V_GAP);
    grid.addRow(0, label("Key", "authoring.tutorial.params.customKey"), new Label(key));
    grid.addRow(1, label("Type", "authoring.tutorial.params.customType"), typeBox);
    grid.addRow(2, label("Default", "authoring.tutorial.params.customDefault"), defField);

    HBox foot = new HBox(removeRuleButton(key));
    foot.setAlignment(Pos.CENTER_RIGHT);

    card.getChildren().addAll(title, grid, foot);
    return card;
  }

  /** "Remove" button used by both card variants; deletes {@code key} and rebuilds the card list. */
  private Button removeRuleButton(String key) {
    Button btn = new Button("Remove");
    btn.getStyleClass().add("action-btn");
    btn.setOnAction(ev -> {
      params.remove(key);
      rebuildCards();
    });
    return btn;
  }

  private void applyBlackjackTemplate() {
    params.put("bustThreshold", new GameParameter("number", GameDefaults.DEFAULT_BUST_THRESHOLD));
    params.put("minBet", new GameParameter("number", GameDefaults.DEFAULT_MIN_BET));
    params.put("maxBet", new GameParameter("number", GameDefaults.DEFAULT_BLACKJACK_TEMPLATE_MAX_BET));
    params.put("dealerStandThreshold",
        new GameParameter("number", GameDefaults.DEFAULT_STAND_THRESHOLD));
    rebuildCards();
  }

  private void confirmClearAll() {
    Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
    confirm.setTitle("Clear rules");
    confirm.setHeaderText("Remove all game parameters?");
    confirm.setContentText("This cannot be undone from this dialog except by reloading the file.");
    confirm.getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
    confirm.showAndWait().ifPresent(bt -> {
      if (bt == ButtonType.OK) {
        params.clear();
        rebuildCards();
      }
    });
  }

  private void showAddCustomDialog() {
    Dialog<ButtonType> dlg = new Dialog<>();
    dlg.setTitle("Add custom rule");
    dlg.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

    TextField nameField = new TextField();
    nameField.setPromptText("parameter name");
    ComboBox<String> typeBox = new ComboBox<>();
    typeBox.getItems().addAll("number", "string", "boolean");
    typeBox.setValue("number");
    TextField defField = new TextField();
    defField.setPromptText("default value");

    GridPane grid = new GridPane();
    grid.setHgap(ADD_CUSTOM_GRID_H_GAP);
    grid.setVgap(ADD_CUSTOM_GRID_V_GAP);
    grid.addRow(0, new Label("Name"), nameField);
    grid.addRow(1, new Label("Type"), typeBox);
    grid.addRow(2, new Label("Default"), defField);
    dlg.getDialogPane().setContent(grid);

    dlg.showAndWait().ifPresent(bt -> {
      if (bt != ButtonType.OK) {
        return;
      }
      String name = nameField.getText().trim();
      if (name.isEmpty() || params.containsKey(name)) {
        return;
      }
      Object val = parseDefault(typeBox.getValue(), defField.getText().trim());
      params.put(name, new GameParameter(typeBox.getValue(), val));
      rebuildCards();
    });
  }

  private static int toInt(Object v, int fallback) {
    if (v instanceof Number n) {
      return n.intValue();
    }
    return fallback;
  }

  private static int clamp(int v, int min, int max) {
    return Math.max(min, Math.min(max, v));
  }

  private Object parseDefault(String type, String text) {
    if (text.isEmpty()) {
      return null;
    }
    return switch (type) {
      case "number" -> {
        try {
          yield Integer.parseInt(text);
        } catch (NumberFormatException e) {
          try {
            yield Double.parseDouble(text);
          } catch (NumberFormatException e2) {
            yield 0;
          }
        }
      }
      case "boolean" -> Boolean.parseBoolean(text);
      default -> text;
    };
  }

  private static Label label(String text, String tutorialBundleKey) {
    Label l = new Label(text);
    l.getStyleClass().add("authoring-label");
    AuthoringTutorial.register(l, tutorialBundleKey);
    return l;
  }
}
