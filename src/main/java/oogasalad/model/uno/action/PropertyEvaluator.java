package oogasalad.model.uno.action;

import java.util.Objects;

/** Compares two values produced by {@link PropertyFunction} (default {@link #EQUALS}). */
public enum PropertyEvaluator {
  EQUALS {
    @Override
    public boolean eval(Object left, Object right) {
      return Objects.equals(left, right);
    }
  },
  GTE {
    @Override
    @SuppressWarnings("unchecked")
    public boolean eval(Object left, Object right) {
      if (left == null || right == null) {
        return false;
      }
      return ((Comparable<Object>) left).compareTo(right) >= 0;
    }
  },
  LT {
    @Override
    @SuppressWarnings("unchecked")
    public boolean eval(Object left, Object right) {
      if (left == null || right == null) {
        return false;
      }
      return ((Comparable<Object>) left).compareTo(right) < 0;
    }
  };

  public abstract boolean eval(Object left, Object right);
}
