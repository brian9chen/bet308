package oogasalad.model.uno.action;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import oogasalad.model.uno.card.UNOCard;

/**
 * Data-driven play matcher: {@code n} controls how many {@link PropertyPayload}s must succeed.
 *
 * <p><b>Design</b>: One class replaces per-feature subclasses (same color, same rank, parity, wild).
 * Rules stay serializable as lists of payloads. Tradeoff: invalid {@code prop} names fail at
 * runtime; wild <em>discard pile</em> (“play anything”) is better handled in rules unless modeled
 * with a payload that compares the top card to a literal.
 *
 * <p>Semantics: count how many payloads pass {@code evaluator(func(played.prop), func(top.prop))}
 * (or vs literal when set). If {@code exactlyN} is false, {@code hasMatch} is true when {@code
 * count &gt;= n} (e.g. classic UNO: {@code n == 1} with four payloads = ANY_OF). If {@code exactlyN}
 * is true, require {@code count == n} (e.g. exactly-one style constraints).
 */
public final class MatchCardCondition {

  private final int n;
  private final boolean exactlyN;
  private final List<PropertyPayload> payloads;

  public MatchCardCondition(int n, boolean exactlyN, List<PropertyPayload> payloads) {
    if (n < 0) {
      throw new IllegalArgumentException("n must be non-negative");
    }
    this.n = n;
    this.exactlyN = exactlyN;
    this.payloads = List.copyOf(Objects.requireNonNull(payloads, "payloads"));
  }

  /** At-least-{@code n} successes (typical ANY_OF / ALL_OF encoding). */
  public MatchCardCondition(int n, List<PropertyPayload> payloads) {
    this(n, false, payloads);
  }

  public int n() {
    return n;
  }

  public boolean exactlyN() {
    return exactlyN;
  }

  public List<PropertyPayload> payloads() {
    return payloads;
  }

  /**
   * @param played    card being played
   * @param topDiscard visible discard; empty optional means no discard yet (no match)
   */
  public boolean hasMatch(UNOCard played, Optional<UNOCard> topDiscard) {
    Objects.requireNonNull(played, "played");
    Objects.requireNonNull(topDiscard, "topDiscard");
    if (topDiscard.isEmpty()) {
      return false;
    }
    UNOCard top = topDiscard.get();
    if (n > payloads.size()) {
      return false;
    }
    int count = 0;
    for (PropertyPayload p : payloads) {
      if (evalPayload(p, played, top)) {
        count++;
      }
    }
    return exactlyN ? count == n : count >= n;
  }

  private static boolean evalPayload(PropertyPayload p, UNOCard played, UNOCard top) {
    Object playedRaw = extract(played, p.prop());
    Object topRaw = extract(top, p.prop());
    List<Object> args = p.functionArgs();
    Object left = p.function().apply(playedRaw, args);
    Object right;
    if (p.literalRight().isPresent()) {
      right = coerceLiteral(left, p.literalRight().get());
    } else {
      right = p.function().apply(topRaw, args);
    }
    // Plain number cards have no CardEffect; Objects.equals(null, null) must not count as a match
    // for the "effect" row (that row is for Skip/Reverse/Draw-on-Draw matching).
    if ("effect".equals(p.prop()) && left == null && right == null) {
      return false;
    }
    return p.evaluator().eval(left, right);
  }

  private static Object extract(UNOCard c, String prop) {
    return switch (prop) {
      case "color" -> c.color().toLowerCase(Locale.ROOT);
      case "rank" -> c.rank().orElse(null);
      case "effect" ->
          c.effect().map(e -> e.getClass().getName()).orElse(null);
      default -> throw new IllegalArgumentException("Unknown property: " + prop);
    };
  }

  private static Object coerceLiteral(Object leftSample, String literal) {
    if (leftSample instanceof Integer) {
      try {
        return Integer.parseInt(literal.trim());
      } catch (NumberFormatException e) {
        throw new IllegalArgumentException("literal must parse as int for rank: " + literal, e);
      }
    }
    return literal;
  }

  /** Wrap as a {@link Condition} for {@link UnoAction}. */
  public Condition asCondition() {
    return ctx -> hasMatch(ctx.played(), ctx.topDiscard());
  }

  /** Classic UNO: any of same color, same rank, same effect class, or played card is wild. */
  public static MatchCardCondition classicUno() {
    return new MatchCardCondition(
        1,
        List.of(
            new PropertyPayload(
                "color",
                PropertyFunction.IDENTITY,
                List.of(),
                PropertyEvaluator.EQUALS,
                Optional.empty()),
            new PropertyPayload(
                "rank",
                PropertyFunction.IDENTITY,
                List.of(),
                PropertyEvaluator.EQUALS,
                Optional.empty()),
            new PropertyPayload(
                "effect",
                PropertyFunction.IDENTITY,
                List.of(),
                PropertyEvaluator.EQUALS,
                Optional.empty()),
            new PropertyPayload(
                "color",
                PropertyFunction.IDENTITY,
                List.of(),
                PropertyEvaluator.EQUALS,
                Optional.of("wild"))));
  }
}
