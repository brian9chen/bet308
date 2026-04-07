package oogasalad.model.uno.card;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Resolves config effect ids to {@link CardEffect} instances when building the deck. */
public final class CardEffectIds {

  private CardEffectIds() {}

  /**
   * @param raw     effect id from config, or null/blank for none
   * @param payload effect parameters (copied into {@link UNOCard} and {@link EffectContext})
   */
  public static CardEffect resolve(String raw, List<Object> payload) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    List<Object> p = payload != null ? payload : List.of();
    return switch (raw.trim().toUpperCase(Locale.ROOT)) {
      case "SKIP" -> new SkipTurnEffect();
      case "REVERSE" -> new ReverseTurnEffect();
      case "DRAW" -> new DrawCardEffect(parsePositiveCount(p, 1));
      default -> throw new IllegalArgumentException("Unknown card effect id: " + raw);
    };
  }

  private static int parsePositiveCount(List<Object> payload, int defaultCount) {
    if (payload.isEmpty()) {
      if (defaultCount < 1) {
        throw new IllegalArgumentException("draw count must be positive");
      }
      return defaultCount;
    }
    Object first = payload.get(0);
    int n = toInt(first);
    if (n < 1) {
      throw new IllegalArgumentException("draw count must be positive: " + first);
    }
    return n;
  }

  private static int toInt(Object o) {
    Objects.requireNonNull(o, "payload element");
    return switch (o) {
      case Number num -> num.intValue();
      case String s -> {
        try {
          yield Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
          throw new IllegalArgumentException("cannot parse count from string: " + s, e);
        }
      }
      default -> throw new IllegalArgumentException("cannot parse count from: " + o.getClass());
    };
  }
}
