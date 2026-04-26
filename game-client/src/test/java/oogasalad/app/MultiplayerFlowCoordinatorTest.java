package oogasalad.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests multiplayer flow helper behavior.
 *
 * @author Lydia Jung
 */
class MultiplayerFlowCoordinatorTest {

  private final MultiplayerFlowCoordinator coordinator = new MultiplayerFlowCoordinator();

  @Test
  void shouldTreatAsRoomEndedByPeer_NullCode_False() {
    assertFalse(coordinator.shouldTreatAsRoomEndedByPeer(null));
  }

  @Test
  void shouldTreatAsRoomEndedByPeer_KnownCodes_True() {
    assertTrue(coordinator.shouldTreatAsRoomEndedByPeer("player_left"));
    assertTrue(coordinator.shouldTreatAsRoomEndedByPeer("room_closed"));
    assertTrue(coordinator.shouldTreatAsRoomEndedByPeer(" ROOM_CLOSED "));
    assertTrue(coordinator.shouldTreatAsRoomEndedByPeer("peer_room_closed_event"));
  }

  @Test
  void shouldTreatAsRoomEndedByPeer_OtherCode_False() {
    assertFalse(coordinator.shouldTreatAsRoomEndedByPeer("timeout"));
  }

  @Test
  void buildRoomWebSocketUri_ConcatenatesPath() {
    assertEquals(
        "ws://localhost:7070/ws/game/ABC123",
        MultiplayerFlowCoordinator.buildRoomWebSocketUri("ws://localhost:7070", "ABC123")
            .toString());
  }
}
