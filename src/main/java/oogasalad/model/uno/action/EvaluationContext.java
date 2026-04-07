package oogasalad.model.uno.action;

import java.util.Objects;
import java.util.Optional;
import oogasalad.model.uno.card.UNOCard;

/** Inputs for {@link Condition#evaluate(EvaluationContext)}. */
public record EvaluationContext(UNOCard played, Optional<UNOCard> topDiscard) {

  public EvaluationContext {
    Objects.requireNonNull(played, "played");
    topDiscard = topDiscard != null ? topDiscard : Optional.empty();
  }
}
