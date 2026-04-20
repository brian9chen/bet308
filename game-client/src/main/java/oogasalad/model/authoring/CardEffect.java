package oogasalad.model.authoring;

import java.util.List;
import java.util.Map;

/**
 * Declares the effects triggered when a card of a given rank is played. Instead of encoding card
 * behavior inline in phase logic, authors attach effects to rank names and the engine resolves them
 * automatically when a card is played via a {@code playCard} turn action.
 *
 * @param trigger when the effect fires (e.g. "onPlay")
 * @param effects ordered list of effect descriptors to apply
 * @author Michael Lei
 */
public record CardEffect(
    String trigger,
    List<EffectDescriptor> effects
) {

  /**
   * A single effect to apply when the card effect triggers.
   *
   * @param type the built-in effect type name
   * @param params additional parameters for the effect (e.g. "amount" for penaltyDraw)
   */
  public record EffectDescriptor(
      String type,
      Map<String, Object> params
  ) {

    /** Convenience accessor for an integer parameter with a default. */
    public int intParam(String key, int defaultValue) {
      Object val = params == null ? null : params.get(key);
      if (val instanceof Number n) {
        return n.intValue();
      }
      return defaultValue;
    }
  }
}
