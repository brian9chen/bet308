package oogasalad.view.board;

import java.util.Objects;
import java.util.ResourceBundle;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import oogasalad.view.audio.ButtonClickSound;
import oogasalad.view.audio.GameSoundEffects;
import oogasalad.view.board.roundend.RoundEndOverlay;
import oogasalad.view.board.roundend.TableRoundEndPopup;

/**
 * Root layout for one game session: table view in the center and a scrollable action panel on the
 * right.
 *
 * @author Brian Chen
 * @author Michael Setji
 * @author Andrew Li
 */
public class GameView extends BorderPane {

  private static final double EDGE_PADDING = 12;
  /** Fixed width for the authored-game action rail on the right; table uses remaining width. */
  private static final double ACTION_SIDE_WIDTH = 400;
  private static final int BOTTOM_BAR_HGAP = 10;
  private static final int BOTTOM_BAR_PAD_TOP = 8;
  private static final String STYLE_CLASS_GAME_VIEW = "game-view";
  private static final String DEFAULT_UI_BUNDLE = "i18n.English";

  private final Node tableView;
  private final Node actionPanel;
  private final Node bottomRightControl;
  private final ResourceBundle uiText;
  private final RoundEndOverlay roundEndOverlay;

  /**
   * Same as four-argument constructor using the default English UI bundle for the table overlay.
   *
   * @param tableView          the table/board region; must not be null
   * @param actionPanel        the player controls region; must not be null
   * @param bottomRightControl control anchored bottom-right; must not be null
   */
  public GameView(Node tableView, Node actionPanel, Node bottomRightControl) {
    this(tableView, actionPanel, bottomRightControl, ResourceBundle.getBundle(DEFAULT_UI_BUNDLE));
  }

  /**
   * @param tableView          the table/board region; must not be null
   * @param actionPanel        the player controls region; must not be null
   * @param bottomRightControl control anchored bottom-right; must not be null
   * @param uiText             resource bundle for localized overlay text; must not be null
   */
  public GameView(Node tableView, Node actionPanel, Node bottomRightControl, ResourceBundle uiText) {
    this.tableView = Objects.requireNonNull(tableView, "tableView");
    this.actionPanel = Objects.requireNonNull(actionPanel, "actionPanel");
    this.bottomRightControl = Objects.requireNonNull(bottomRightControl, "bottomRightControl");
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.roundEndOverlay = new RoundEndOverlay(this.uiText);

    StackPane centerStack = new StackPane(this.tableView, this.roundEndOverlay);

    ScrollPane actionScroll = new ScrollPane(this.actionPanel);
    actionScroll.setFitToWidth(true);
    actionScroll.setPrefWidth(ACTION_SIDE_WIDTH);
    actionScroll.setMinWidth(ACTION_SIDE_WIDTH);
    actionScroll.setMaxWidth(ACTION_SIDE_WIDTH);
    actionScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    actionScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
    actionScroll.getStyleClass().add("action-scroll");
    BorderPane.setAlignment(actionScroll, Pos.TOP_RIGHT);

    setCenter(centerStack);
    setRight(actionScroll);
    setBottom(createBottomControlBar());

    setPadding(new Insets(EDGE_PADDING));
    getStyleClass().add(STYLE_CLASS_GAME_VIEW);
    ButtonClickSound.install(this);
  }

  private HBox createBottomControlBar() {
    Region spacer = new Region();
    HBox.setHgrow(spacer, Priority.ALWAYS);

    ToggleButton soundToggle = new ToggleButton(soundEffectsToggleLabel());
    soundToggle.getStyleClass().addAll("action-btn", "sound-effects-toggle");
    soundToggle.setSelected(GameSoundEffects.isSoundEffectsEnabled());
    soundToggle
        .selectedProperty()
        .addListener((obs, was, now) -> GameSoundEffects.setSoundEffectsEnabled(now));
    String tipKey = "game.soundEffects.tooltip";
    if (uiText.containsKey(tipKey)) {
      soundToggle.setTooltip(new Tooltip(uiText.getString(tipKey)));
    }

    HBox bottomBar = new HBox(BOTTOM_BAR_HGAP, spacer, soundToggle, bottomRightControl);
    bottomBar.setAlignment(Pos.CENTER_RIGHT);
    bottomBar.setPadding(new Insets(BOTTOM_BAR_PAD_TOP, 0, 0, 0));
    return bottomBar;
  }

  private String soundEffectsToggleLabel() {
    String key = "game.soundEffects";
    if (uiText.containsKey(key)) {
      return uiText.getString(key);
    }
    return "Sound effects";
  }

  public Node getTableView() {
    return tableView;
  }

  public Node getActionPanel() {
    return actionPanel;
  }

  public Node getBottomRightControl() {
    return bottomRightControl;
  }

  /**
   * Round-end banner behavior on the table region only (not over the action rail). Use this type
   * when syncing or dismissing the popup; the concrete node remains an internal child of the
   * center stack.
   *
   * @return table round-end popup; not null
   */
  public TableRoundEndPopup getTableRoundEndPopup() {
    return roundEndOverlay;
  }
}
