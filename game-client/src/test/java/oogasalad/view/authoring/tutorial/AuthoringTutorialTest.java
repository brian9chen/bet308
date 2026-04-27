package oogasalad.view.authoring.tutorial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.scene.layout.VBox;
import org.junit.jupiter.api.Test;

/**
 * @author Lydia Jung
 */
class AuthoringTutorialTest {

  @Test
  void register_WithValidNodeAndBundleKey_marksNodeAndStoresTutorialKey() {
    VBox node = new VBox();

    AuthoringTutorial.register(node, "authoring.tutorial.meta.heading");

    assertTrue(AuthoringTutorial.hasRegisteredKey(node));
    assertEquals("authoring.tutorial.meta.heading", AuthoringTutorial.registeredKey(node));
    assertTrue(node.getStyleClass().contains("authoring-tutorial-target"));
  }

  @Test
  void register_WithBlankOrNullBundleKey_doesNotRegisterNode() {
    VBox blankKeyNode = new VBox();
    VBox nullKeyNode = new VBox();

    AuthoringTutorial.register(blankKeyNode, "   ");
    AuthoringTutorial.register(nullKeyNode, null);

    assertFalse(AuthoringTutorial.hasRegisteredKey(blankKeyNode));
    assertFalse(AuthoringTutorial.hasRegisteredKey(nullKeyNode));
    assertFalse(blankKeyNode.getStyleClass().contains("authoring-tutorial-target"));
    assertFalse(nullKeyNode.getStyleClass().contains("authoring-tutorial-target"));
  }

  @Test
  void registeredKey_WhenNodeNeverRegistered_returnsNull() {
    VBox node = new VBox();
    assertNull(AuthoringTutorial.registeredKey(node));
  }
}
