package oogasalad.model.uno.action;

import java.util.Locale;
import java.util.Objects;

/** Resolves effect id strings from config to {@link UnoActionEffect} instances. */
public final class UnoActionEffectIds {

  public static final String CARD_PLAY = "CARD_PLAY";

  private UnoActionEffectIds() {}

  public static UnoActionEffect resolve(String raw) {
    if (raw == null || raw.isBlank()) {
      return CardPlayEffect.INSTANCE;
    }
    return switch (raw.trim().toUpperCase(Locale.ROOT)) {
      case CARD_PLAY -> CardPlayEffect.INSTANCE;
      default ->
          throw new IllegalArgumentException("Unknown UNO action effect id: " + raw);
    };
  }

  public static UnoActionEffect resolveForActionId(String actionId, String effectId) {
    Objects.requireNonNull(actionId, "actionId");
    if (effectId == null || effectId.isBlank()) {
      return defaultEffectForActionId(actionId);
    }
    return resolve(effectId);
  }

  private static UnoActionEffect defaultEffectForActionId(String actionId) {
    if ("PLAY_CARD".equalsIgnoreCase(actionId)) {
      return CardPlayEffect.INSTANCE;
    }
    throw new IllegalArgumentException("No default effect for action id: " + actionId);
  }
}
