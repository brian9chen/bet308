package oogasalad.network.protocol;

/** @author Lydia Jung */
public record WireCardDto(String instanceId, String cardTypeId, boolean faceUp) {

  public WireCardDto {
    if (instanceId == null || instanceId.isBlank()) {
      throw new IllegalArgumentException("instanceId");
    }
  }
}
