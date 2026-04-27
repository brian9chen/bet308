package oogasalad.view.authoring.tutorial;

import javafx.scene.Node;

/**
 * Marks nodes so tutorial mode can show contextual help on click.
 *
 * @author Lydia Jung
 */
public final class AuthoringTutorial {

  private static final String BUNDLE_KEY_PROP = "authoringTutorialBundleKey";

  private AuthoringTutorial() {}

  public static void register(Node node, String bundleKey) {
    if (node == null || bundleKey == null || bundleKey.isBlank()) {
      return;
    }
    node.getProperties().put(BUNDLE_KEY_PROP, bundleKey);
    if (!node.getStyleClass().contains("authoring-tutorial-target")) {
      node.getStyleClass().add("authoring-tutorial-target");
    }
  }

  static boolean hasRegisteredKey(Node node) {
    return registeredKey(node) != null;
  }

  static String registeredKey(Node node) {
    if (node == null) {
      return null;
    }
    Object raw = node.getProperties().get(BUNDLE_KEY_PROP);
    return raw instanceof String key ? key : null;
  }
}
