package oogasalad.network.protocol;

import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.CardTemplate;

/**
 * @author Lydia Jung
 */
public final class NetworkDisplayCards {

  public static final String HIDDEN_TYPE_ID = "__network_hidden";

  private static final CardTemplate HIDDEN_TEMPLATE =
      new CardTemplate(
          HIDDEN_TYPE_ID,
          "Hidden",
          "Hidden",
          "?",
          "Black",
          List.of(),
          List.of(),
          null,
          null);

  private NetworkDisplayCards() {}

  public static Map<String, CardTemplate> hiddenTypeOnly() {
    return Map.of(HIDDEN_TYPE_ID, HIDDEN_TEMPLATE);
  }
}
