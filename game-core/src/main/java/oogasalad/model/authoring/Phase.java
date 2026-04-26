package oogasalad.model.authoring;

import java.util.ArrayList;
import java.util.List;

/**
 * A gameflow phase containing an ordered list of steps to execute. Steps live in a modifiable list
 * so authoring UIs can replace or remove entries without rebuilding the whole phase.
 *
 * <p>Phase 4: this type changed from an immutable record to a mutable class so steps can be
 * updated in place during sentence-card editing.
 *
 * @author Michael Lei
 * @author Andrew Li
 */
public final class Phase {

  private final ArrayList<Step> steps;

  /**
   * Creates a phase whose steps are copied into a new modifiable list.
   *
   * @param steps initial steps; null is treated as empty
   */
  public Phase(List<Step> steps) {
    this.steps = new ArrayList<>(steps != null ? steps : List.of());
  }

  /**
   * Returns the live step list for this phase. Mutations change this phase immediately. Do not keep
   * a reference to this list across authoring operations that replace the whole list from another
   * code path without refreshing your view.
   *
   * @return the same list instance until the phase object is discarded
   */
  public List<Step> getSteps() {
    return steps;
  }

  /**
   * Same list as getSteps. Kept for call sites that used the old record accessor name.
   *
   * @return the modifiable step list
   */
  public List<Step> steps() {
    return steps;
  }

  /**
   * Replaces the step at the given index.
   *
   * @param index zero-based index
   * @param step the new step value
   */
  public void setStep(int index, Step step) {
    steps.set(index, step);
  }

  /**
   * Removes the step at the given index.
   *
   * @param index zero-based index
   */
  public void removeStep(int index) {
    steps.remove(index);
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof Phase other)) {
      return false;
    }
    return steps.equals(other.steps);
  }

  @Override
  public int hashCode() {
    return steps.hashCode();
  }
}
