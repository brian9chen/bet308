package oogasalad.model.rules;

import java.util.Optional;

/**
 * Outcome of validating an action for UI or engine messaging.
 *
 * @param valid whether the action is allowed
 * @param message optional rejection reason
 * @author Michael Lei
 */
public record ValidationResult(boolean valid, Optional<String> message) {

  public static ValidationResult ok() {
    return new ValidationResult(true, Optional.empty());
  }

  public static ValidationResult invalid(String reason) {
    return new ValidationResult(false, Optional.ofNullable(reason));
  }
}
