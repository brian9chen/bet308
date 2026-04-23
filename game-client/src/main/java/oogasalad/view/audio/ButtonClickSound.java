package oogasalad.view.audio;

import javafx.scene.Node;
import javafx.scene.control.ButtonBase;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;

/**
 * Plays buttonclick.wav for primary clicks on enabled ButtonBase controls inside a subtree.
 */
public final class ButtonClickSound {

  private ButtonClickSound() {}

  /**
   * Installs a capturing click handler on the given root. Clicks on descendants that resolve to an
   * enabled Button or ToggleButton (ButtonBase) trigger the sound.
   *
   * @param root node whose subtree is monitored; must not be null
   */
  public static void install(Node root) {
    root.addEventFilter(MouseEvent.MOUSE_CLICKED, ButtonClickSound::handleMouseClicked);
  }

  private static void handleMouseClicked(MouseEvent e) {
    if (e.getButton() != MouseButton.PRIMARY || !e.isStillSincePress()) {
      return;
    }
    Object t = e.getTarget();
    if (!(t instanceof Node start)) {
      return;
    }
    for (Node n = start; n != null; n = n.getParent()) {
      if (n instanceof ButtonBase bb) {
        if (!bb.isDisabled()) {
          GameSoundEffects.playButtonClick();
        }
        return;
      }
    }
  }
}
