package oogasalad.model.uno.action;

import java.util.List;
import java.util.Objects;

/**
 * Property transforms used when matching played vs discard. Each constant validates its positional
 * {@link List} arguments then applies the transform to the extracted property {@code value}.
 */
public enum PropertyFunction {
  IDENTITY {
    @Override
    public void validateArgs(List<Object> args) {
      if (!args.isEmpty()) {
        throw new IllegalArgumentException(
            "IDENTITY does not accept arguments; got " + args.size());
      }
    }

    @Override
    public Object apply(Object value, List<Object> args) {
      return value;
    }
  },
  REMAINDER {
    @Override
    public void validateArgs(List<Object> args) {
      if (args.size() < 1) {
        throw new IllegalArgumentException(
            "REMAINDER requires at least one argument (positive divisor)");
      }
      requirePositiveInt(args.get(0), "divisor");
    }

    @Override
    public Object apply(Object value, List<Object> args) {
      if (value == null) {
        return null;
      }
      if (!(value instanceof Integer i)) {
        throw new IllegalArgumentException("REMAINDER requires Integer rank, got: " + value);
      }
      int divisor = requirePositiveInt(args.get(0), "divisor");
      return i % divisor;
    }
  },
  MIN {
    @Override
    public void validateArgs(List<Object> args) {
      if (args.size() < 2) {
        throw new IllegalArgumentException("MIN requires two numeric arguments");
      }
      toDouble(args.get(0));
      toDouble(args.get(1));
    }

    @Override
    public Object apply(Object value, List<Object> args) {
      return Math.min(toDouble(args.get(0)), toDouble(args.get(1)));
    }
  };

  /** Ensures {@code args} satisfies arity and types for this function. */
  public abstract void validateArgs(List<Object> args);

  /**
   * Applies this function to {@code value}. Preconditions: {@code args} already passed {@link
   * #validateArgs(List)} (e.g. from {@link PropertyPayload} construction).
   */
  public abstract Object apply(Object value, List<Object> args);

  /** Defensive copy; null → empty unmodifiable list. */
  public static List<Object> normalizeArgs(List<Object> args) {
    if (args == null || args.isEmpty()) {
      return List.of();
    }
    return List.copyOf(args);
  }

  /**
   * Validates {@code args} for {@code fn} then applies. Use when not going through {@link
   * PropertyPayload}.
   */
  public static Object callFunction(PropertyFunction fn, Object value, List<Object> args) {
    Objects.requireNonNull(fn, "fn");
    List<Object> a = normalizeArgs(args);
    fn.validateArgs(a);
    return fn.apply(value, a);
  }

  static int requirePositiveInt(Object value, String paramLabel) {
    if (value == null) {
      throw new IllegalArgumentException("Argument '" + paramLabel + "' must not be null");
    }
    int v;
    if (value instanceof Number n) {
      v = n.intValue();
    } else if (value instanceof String s) {
      try {
        v = Integer.parseInt(s.trim());
      } catch (NumberFormatException e) {
        throw new IllegalArgumentException(
            "Argument '" + paramLabel + "' must be a positive integer, got: " + value, e);
      }
    } else {
      throw new IllegalArgumentException(
          "Argument '" + paramLabel + "' must be a Number or String, got: "
              + value.getClass().getName());
    }
    if (v <= 0) {
      throw new IllegalArgumentException(
          "Argument '" + paramLabel + "' must be positive, got: " + v);
    }
    return v;
  }

  static double toDouble(Object value) {
    if (value == null) {
      throw new IllegalArgumentException("MIN arguments must not be null");
    }
    if (value instanceof Number n) {
      return n.doubleValue();
    }
    if (value instanceof String s) {
      return Double.parseDouble(s.trim());
    }
    throw new IllegalArgumentException(
        "Expected number or numeric String, got: " + value.getClass().getName());
  }
}
