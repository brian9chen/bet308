package oogasalad.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * @author Lydia Jung
 */
class NetworkGameRegistryTest {

  @Test
  void pathFor_nullGameType_returnsEmpty() {
    assertTrue(NetworkGameRegistry.pathFor(null).isEmpty());
  }

  @Test
  void pathFor_registeredTypeCaseInsensitive_returnsPath() {
    assertEquals(
        "data/games/network/uno_network.json",
        NetworkGameRegistry.pathFor("  UNO  ").orElseThrow());
    assertEquals(
        "data/games/network/poker_network.json",
        NetworkGameRegistry.pathFor("Poker").orElseThrow());
  }

  @Test
  void pathFor_unknownType_returnsEmpty() {
    assertTrue(NetworkGameRegistry.pathFor("chess").isEmpty());
  }

  @Test
  void supportedGameTypes_returnsRegisteredKeys() {
    assertEquals(Set.of("poker", "uno"), NetworkGameRegistry.supportedGameTypes());
  }

  @Test
  void isSupported_knownGame_returnsTrue() {
    assertTrue(NetworkGameRegistry.isSupported("uno"));
  }

  @Test
  void isSupported_unknownGame_returnsFalse() {
    assertFalse(NetworkGameRegistry.isSupported("not_registered"));
  }
}
