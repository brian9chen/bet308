package oogasalad.model.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class HumanPlayerTest {

  @Test
  void constructor_setsNameAndBalance() {
    HumanPlayer player = new HumanPlayer("p1", 200);
    assertEquals("p1", player.getName());
    assertEquals(200, player.getBalance());
  }

  @Test
  void constructor_negativeBalance_throwsIllegalArgumentException() {
    assertThrows(IllegalArgumentException.class, () -> new HumanPlayer("p1", -1));
  }
}
