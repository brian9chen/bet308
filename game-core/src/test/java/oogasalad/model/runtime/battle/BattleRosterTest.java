package oogasalad.model.runtime.battle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BattleRosterTest {

  @Test
  void register_StoresStateByInstanceId() {
    BattleRoster r = new BattleRoster();
    BattleCardState s = r.register("card_0", 50);
    assertNotNull(s);
    assertEquals(50, s.maxHp());
    assertEquals(50, s.currentHp());
    assertTrue(r.contains("card_0"));
    assertEquals(s, r.get("card_0"));
  }

  @Test
  void register_OverwritesExisting() {
    BattleRoster r = new BattleRoster();
    BattleCardState first = r.register("card_0", 50);
    first.damage(20);
    BattleCardState second = r.register("card_0", 80);
    assertEquals(80, second.currentHp(), "fresh registration resets HP");
    assertEquals(80, r.get("card_0").currentHp());
  }

  @Test
  void get_NullOrMissing_ReturnsNull() {
    BattleRoster r = new BattleRoster();
    assertNull(r.get(null));
    assertNull(r.get("missing"));
    assertFalse(r.contains(null));
  }

  @Test
  void clear_RemovesAllEntries() {
    BattleRoster r = new BattleRoster();
    r.register("a", 10);
    r.register("b", 20);
    assertEquals(2, r.size());
    r.clear();
    assertEquals(0, r.size());
  }
}
