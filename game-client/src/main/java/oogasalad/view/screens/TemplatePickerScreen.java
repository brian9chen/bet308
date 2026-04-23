package oogasalad.view.screens;

import java.util.List;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Template picker screen shown when the user creates a new game. Displays a grid of template cards
 * (Blackjack, Poker, UNO, War, Go Fish, Custom) that pre-populate the authoring environment.
 *
 * @author Brian Chen
 */
public class TemplatePickerScreen {

  private final ResourceBundle uiText;

  /**
   * Immutable descriptor for a single game template card.
   */
  public record TemplateInfo(
      String id,
      String emoji,
      String name,
      String playerRange,
      String description,
      String jsonPath
  ) {}

  private static final List<TemplateInfo> TEMPLATES = List.of(
      new TemplateInfo("blackjack", "\uD83C\uDCCF", "Blackjack", "1–4 players",
          "Classic casino game — get as close to 21 as possible", "data/games/default/blackjack.json"),
      new TemplateInfo("poker", "\uD83C\uDCA1", "Poker", "2–6 players",
          "Five-card draw — best poker hand wins the pot", "data/games/poker.json"),
      new TemplateInfo("uno", "\uD83C\uDF08", "UNO", "2–8 players",
          "Match cards by color or number to empty your hand", "data/games/default/uno.json"),
      new TemplateInfo("war", "\u2694\uFE0F", "War", "2 players",
          "Flip and compare — highest card wins the round", "data/games/war.json"),
      new TemplateInfo("gofish", "\uD83D\uDC1F", "Go Fish", "2–5 players",
          "Ask opponents for cards and collect matching sets", "data/games/go_fish.json"),
      new TemplateInfo("custom", "\u2728", "Custom", "Any",
          "Start from a blank canvas and build your own", null)
  );

  public TemplatePickerScreen(ResourceBundle uiText) {
    this.uiText = Objects.requireNonNull(uiText, "uiText");
  }

  /**
   * Builds the template picker scene.
   *
   * @param onTemplateSelected receives the JSON path of the chosen template, or null for Custom
   * @param onBack             callback to return to the splash screen
   * @param requestedWidth  scene width
   * @param requestedHeight scene height
   * @return fully assembled scene
   */
  public Scene buildScene(
      Consumer<String> onTemplateSelected,
      Runnable onBack,
      double requestedWidth,
      double requestedHeight
  ) {
    Objects.requireNonNull(onTemplateSelected, "onTemplateSelected");
    Objects.requireNonNull(onBack, "onBack");

    Button backBtn = new Button("\u2190 Back");
    backBtn.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");
    backBtn.setOnAction(e -> onBack.run());

    Region spacer = new Region();
    HBox.setHgrow(spacer, Priority.ALWAYS);

    HBox topBar = new HBox(backBtn, spacer);
    topBar.setAlignment(Pos.CENTER_LEFT);
    topBar.setPadding(new Insets(16, 24, 0, 24));

    Label title = new Label("Choose a Template");
    title.getStyleClass().add("template-picker-title");

    Label subtitle = new Label("Start with a pre-built game definition or create from scratch");
    subtitle.getStyleClass().add("template-picker-subtitle");

    FlowPane grid = new FlowPane(24, 24);
    grid.setAlignment(Pos.CENTER);
    grid.setPadding(new Insets(10, 40, 40, 40));
    grid.setPrefWrapLength(780);

    for (TemplateInfo info : TEMPLATES) {
      grid.getChildren().add(buildTemplateCard(info, onTemplateSelected));
    }

    VBox root = new VBox(16, topBar, title, subtitle, grid);
    root.setAlignment(Pos.TOP_CENTER);
    root.getStyleClass().add("template-picker-screen");

    return new Scene(root, requestedWidth, requestedHeight);
  }

  /**
   * Returns the list of available templates (useful for testing).
   */
  public static List<TemplateInfo> getTemplates() {
    return TEMPLATES;
  }

  private VBox buildTemplateCard(TemplateInfo info, Consumer<String> onSelect) {
    Label emoji = new Label(info.emoji());
    emoji.getStyleClass().add("template-card-emoji");

    Label name = new Label(info.name());
    name.getStyleClass().add("template-card-name");

    Label players = new Label(info.playerRange());
    players.getStyleClass().add("template-card-players");

    Label desc = new Label(info.description());
    desc.getStyleClass().add("template-card-desc");
    desc.setWrapText(true);
    desc.setMaxWidth(200);

    VBox card = new VBox(8, emoji, name, players, desc);
    card.setAlignment(Pos.TOP_CENTER);
    card.setPrefWidth(230);
    card.setPrefHeight(200);
    card.getStyleClass().add("template-card");
    card.setCursor(Cursor.HAND);

    card.setOnMouseClicked(e -> onSelect.accept(info.jsonPath()));

    return card;
  }
}
