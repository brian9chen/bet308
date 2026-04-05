package oogasalad.model.uno.action;

/**
 * Transforms a property value before {@link PropertyEvaluator} runs. {@link #REMAINDER} uses
 * {@code modDivisor} (e.g. 2 for rank parity).
 */
public enum PropertyFunction {
  IDENTITY {
    @Override
    public Object apply(Object value, int modDivisor) {
      return value;
    }
  },
  REMAINDER {
    @Override
    public Object apply(Object value, int modDivisor) {
      if (value == null) {
        return null;
      }
      if (!(value instanceof Integer i)) {
        throw new IllegalArgumentException("REMAINDER requires Integer rank, got: " + value);
      }
      if (modDivisor <= 0) {
        throw new IllegalArgumentException("modDivisor must be positive");
      }
      return i % modDivisor;
    }
  };

  public abstract Object apply(Object value, int modDivisor);
}
