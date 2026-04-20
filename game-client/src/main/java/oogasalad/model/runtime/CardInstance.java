package oogasalad.model.runtime;

import java.util.Objects;

/**
 * A runtime card instance. Each instance has a unique id (even if multiple instances share the same
 * card type) and tracks its face-up/face-down orientation independently.
 *
 * @author Michael Lei
 */
public class CardInstance {

  private final String instanceId;
  private final String cardTypeId;
  private boolean faceUp;

  /**
   * @param instanceId unique runtime id for this instance
   * @param cardTypeId the card template type this instance was created from
   * @param faceUp initial visibility
   */
  public CardInstance(String instanceId, String cardTypeId, boolean faceUp) {
    this.instanceId = Objects.requireNonNull(instanceId, "instanceId");
    this.cardTypeId = Objects.requireNonNull(cardTypeId, "cardTypeId");
    this.faceUp = faceUp;
  }

  public String instanceId() {
    return instanceId;
  }

  public String cardTypeId() {
    return cardTypeId;
  }

  public boolean isFaceUp() {
    return faceUp;
  }

  public void setFaceUp(boolean faceUp) {
    this.faceUp = faceUp;
  }

  public void flip() {
    this.faceUp = !this.faceUp;
  }

  @Override
  public boolean equals(Object o) {
    return this == o || (o instanceof CardInstance c && instanceId.equals(c.instanceId));
  }

  @Override
  public int hashCode() {
    return instanceId.hashCode();
  }

  @Override
  public String toString() {
    return cardTypeId + "(" + instanceId + ")" + (faceUp ? "↑" : "↓");
  }
}
