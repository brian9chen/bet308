package oogasalad.view.authoring.tutorial;

import java.util.ResourceBundle;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Window;
import oogasalad.view.authoring.AuthoringView;

/**
 * When enabled, intercepts clicks in the authoring scene and shows a short explanation for nodes
 * registered with {@link AuthoringTutorial#register(Node, String)}. The popup uses JavaFX
 * auto-hide so clicking outside closes it.
 *
 * @author Lydia Jung
 * @author Brian Chen
 */
public final class AuthoringTutorialController {

  private static final int POPUP_BODY_MAX_WIDTH = 380;
  private static final int POPUP_V_GAP = 10;
  private static final int POPUP_PAD_TOP = 14;
  private static final int POPUP_PAD_H = 16;
  private static final int POPUP_ANCHOR_OFFSET_Y = 6;

  private final ResourceBundle bundle;
  private final BooleanProperty enabled = new SimpleBooleanProperty(false);
  private final javafx.event.EventHandler<MouseEvent> filter = this::onSceneClick;
  private AuthoringView authoringView;

  public AuthoringTutorialController(ResourceBundle bundle) {
    this.bundle = bundle;
  }

  public BooleanProperty enabledProperty() {
    return enabled;
  }

  public void attach(AuthoringView view) {
    this.authoringView = view;
    enabled.addListener(
        (obs, was, now) -> {
          if (Boolean.TRUE.equals(now)) {
            view.getStyleClass().add("authoring-tutorial-mode");
          } else {
            view.getStyleClass().remove("authoring-tutorial-mode");
          }
        });
    view.sceneProperty()
        .addListener(
            (obs, oldScene, newScene) -> {
              if (oldScene != null) {
                oldScene.removeEventFilter(MouseEvent.MOUSE_CLICKED, filter);
              }
              if (newScene != null) {
                newScene.addEventFilter(MouseEvent.MOUSE_CLICKED, filter);
              }
            });
    Scene sc = view.getScene();
    if (sc != null) {
      sc.addEventFilter(MouseEvent.MOUSE_CLICKED, filter);
    }
  }

  private void onSceneClick(MouseEvent event) {
    if (!enabled.get() || authoringView == null) {
      return;
    }
    if (!(event.getTarget() instanceof Node target)) {
      return;
    }
    if (target.getScene() == null) {
      return;
    }
    if (!isUnderAuthoringRoot(target)) {
      return;
    }
    if (isInsideTextInput(target) || isTutorialToggle(target)) {
      return;
    }
    Node tutorialNode = findRegisteredNode(target);
    if (tutorialNode == null) {
      return;
    }
    String bundleKey = AuthoringTutorial.registeredKey(tutorialNode);
    if (bundleKey == null) {
      return;
    }
    String text = resolveText(bundleKey);
    showPopup(tutorialNode, text);
    event.consume();
  }

  private boolean isUnderAuthoringRoot(Node target) {
    for (Node n = target; n != null; n = n.getParent()) {
      if (n == authoringView) {
        return true;
      }
    }
    return false;
  }

  private static boolean isInsideTextInput(Node target) {
    for (Node n = target; n != null; n = n.getParent()) {
      if (n instanceof TextInputControl) {
        return true;
      }
    }
    return false;
  }

  private static boolean isTutorialToggle(Node target) {
    for (Node n = target; n != null; n = n.getParent()) {
      if (n.getStyleClass().contains("authoring-tutorial-toggle")) {
        return true;
      }
    }
    return false;
  }

  private Node findRegisteredNode(Node target) {
    for (Node n = target; n != null; n = n.getParent()) {
      if (n == authoringView) {
        break;
      }
      if (AuthoringTutorial.hasRegisteredKey(n)) {
        return n;
      }
    }
    return null;
  }

  private String resolveText(String bundleKey) {
    if (bundle.containsKey(bundleKey)) {
      return bundle.getString(bundleKey);
    }
    if (bundle.containsKey("authoring.tutorial.missing")) {
      return bundle.getString("authoring.tutorial.missing");
    }
    return bundleKey;
  }

  private void showPopup(Node anchor, String text) {
    Window owner = anchor.getScene() != null ? anchor.getScene().getWindow() : null;
    if (owner == null) {
      return;
    }
    Popup popup = new Popup();
    popup.setAutoHide(true);

    Label body = new Label(text);
    body.setWrapText(true);
    body.setMaxWidth(POPUP_BODY_MAX_WIDTH);
    body.getStyleClass().add("authoring-tutorial-popup-body");

    Label dismissHint = new Label(bundle.getString("authoring.tutorial.dismissHint"));
    dismissHint.getStyleClass().add("authoring-tutorial-popup-dismiss");

    VBox root = new VBox(POPUP_V_GAP, body, dismissHint);
    root.setPadding(new Insets(POPUP_PAD_TOP, POPUP_PAD_H, POPUP_PAD_TOP, POPUP_PAD_H));
    root.getStyleClass().add("authoring-tutorial-popup");
    popup.getContent().add(root);

    double anchorScreenX = anchor.localToScreen(anchor.getBoundsInLocal()).getMinX();
    double anchorScreenY = anchor.localToScreen(anchor.getBoundsInLocal()).getMaxY()
        + POPUP_ANCHOR_OFFSET_Y;
    popup.show(owner, anchorScreenX, anchorScreenY);
  }
}
