package oogasalad.net;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import oogasalad.model.authoring.GameDefinition;
import org.junit.jupiter.api.Test;

class NetworkGameDefinitionsTest {

  @Test
  void load_Poker_Succeeds() throws Exception {
    GameDefinition def = NetworkGameDefinitions.load("poker");
    assertNotNull(def);
  }

  @Test
  void load_Uno_Succeeds() throws Exception {
    GameDefinition def = NetworkGameDefinitions.load("uno");
    assertNotNull(def);
  }

  @Test
  void load_UnknownGameType_ThrowsIllegalArgumentException() {
    assertThrows(
        IllegalArgumentException.class,
        () -> NetworkGameDefinitions.load("definitely_not_a_registered_game_type"));
  }
}
